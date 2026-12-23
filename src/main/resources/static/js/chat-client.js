/**
 * WebSocket STOMP Client cho hệ thống Hỗ trợ Khách hàng Trực tuyến
 * - Kết nối SockJS + STOMP tới endpoint /ws
 * - Gửi tin nhắn qua /app/chat.send
 * - Nhận tin nhắn thời gian thực từ /topic/conversation.{id}
 * - Nhận thông báo tin nhắn mới & cập nhật trạng thái online/offline tức thì
 * - Hỗ trợ tự động kết nối lại và nút kết nối lại thủ công khi mất mạng
 */
(function () {
    'use strict';

    window.SupportChatClient = function (config) {
        const state = {
            currentUsername: config.currentUsername,
            currentRole: config.currentRole,
            activeConversationId: config.activeConversationId ? Number(config.activeConversationId) : null,
            conversations: [],
            filterTab: 'ALL',
            searchQuery: '',
            stompClient: null,
            connected: false,
            activeConvSub: null,
            activeReadSub: null,
            activeTypingSub: null,
            activeStatusSub: null,
            reconnectTimer: null,
            pingInterval: null,
            typingTimer: null,
            hideTypingTimer: null,
            soundEnabled: true,
            latencyMs: null,
            selectedRating: 5
        };

        // DOM Elements
        const el = {
            convList: document.getElementById('conversationList'),
            chatMessages: document.getElementById('chatMessages'),
            chatForm: document.getElementById('chatForm'),
            messageInput: document.getElementById('messageInput'),
            sendBtn: document.getElementById('sendBtn'),
            wsStatusPill: document.getElementById('wsStatusPill'),
            wsStatusText: document.getElementById('wsStatusText'),
            reconnectBtn: document.getElementById('reconnectBtn'),
            headerName: document.getElementById('chatHeaderName'),
            headerSubtitle: document.getElementById('chatHeaderSubtitle'),
            headerAvatar: document.getElementById('chatHeaderAvatar'),
            headerOnlineDot: document.getElementById('chatHeaderOnlineDot'),
            headerStatusBadge: document.getElementById('chatHeaderStatusBadge'),
            statusActionBtn: document.getElementById('statusActionBtn'),
            searchInput: document.getElementById('conversationSearch'),
            toastContainer: document.getElementById('toastContainer'),
            newConvForm: document.getElementById('newConversationForm'),
            newConvSubject: document.getElementById('newConversationSubject'),
            // Right Customer Info Drawer (Staff View)
            infoAvatar: document.getElementById('infoCustomerAvatar'),
            infoName: document.getElementById('infoCustomerName'),
            infoEmail: document.getElementById('infoCustomerEmail'),
            infoOnlineText: document.getElementById('infoCustomerOnline'),
            infoSubject: document.getElementById('infoConvSubject'),
            infoStaff: document.getElementById('infoAssignedStaff'),
            infoTotalMsg: document.getElementById('infoTotalMessages'),
            // Typing, Emoji & Sound controls
            typingBar: document.getElementById('typingIndicatorBar'),
            typingText: document.getElementById('typingIndicatorText'),
            emojiToggleBtn: document.getElementById('emojiToggleBtn'),
            emojiPopover: document.getElementById('emojiPopover'),
            soundToggleBtn: document.getElementById('soundToggleBtn'),
            // Live STOMP Inspector & Ping/Pong
            inspectorToggleBtn: document.getElementById('wsInspectorToggleBtn'),
            inspectorPanel: document.getElementById('wsInspectorPanel'),
            inspectorLog: document.getElementById('wsInspectorLog'),
            inspectorClearBtn: document.getElementById('wsInspectorClearBtn'),
            inspectorPingBtn: document.getElementById('wsInspectorPingBtn'),
            inspectorLatency: document.getElementById('wsInspectorLatency'),
            // Staff Claim & Customer CSAT
            claimBtn: document.getElementById('claimConvBtn'),
            csatBanner: document.getElementById('csatBanner'),
            csatComment: document.getElementById('csatComment'),
            csatSubmitBtn: document.getElementById('csatSubmitBtn')
        };

        function nowMs() {
            const d = new Date();
            return d.toTimeString().slice(0, 8) + '.' + String(d.getMilliseconds()).padStart(3, '0');
        }

        function logWsFrame(dir, command, destination, payloadObj) {
            if (!el.inspectorLog) return;
            const payloadStr = payloadObj ? JSON.stringify(payloadObj) : '';
            const bytes = new Blob([payloadStr]).size;
            const cls = dir === 'OUT' ? 'ws-badge-out' : (dir === 'IN' ? 'ws-badge-in' : 'ws-badge-sys');
            const arrow = dir === 'OUT' ? 'OUT ↑' : (dir === 'IN' ? 'IN ↓' : 'SYS •');
            const row = document.createElement('div');
            row.className = 'ws-frame-row';
            row.innerHTML = `
                <span class="text-secondary">${nowMs()}</span>
                <span class="ws-badge-dir ${cls}">${arrow} ${escapeHtml(command)}</span>
                <span class="text-info">${escapeHtml(destination)}</span>
                <span class="text-light text-truncate flex-grow-1">${escapeHtml(payloadStr.slice(0, 140))}</span>
                ${bytes > 0 ? `<span class="text-secondary">${bytes}B</span>` : ''}
            `;
            el.inspectorLog.prepend(row);
            while (el.inspectorLog.children.length > 60) {
                el.inspectorLog.removeChild(el.inspectorLog.lastChild);
            }
        }

        function sendPing() {
            if (!state.connected || !state.stompClient) return;
            const payload = { sentAt: Date.now() };
            state.stompClient.send('/app/chat.ping', {}, JSON.stringify(payload));
            logWsFrame('OUT', 'SEND', '/app/chat.ping', payload);
        }

        function playNotificationChime() {
            if (!state.soundEnabled) return;
            try {
                const AudioCtx = window.AudioContext || window.webkitAudioContext;
                if (!AudioCtx) return;
                const ctx = new AudioCtx();
                const osc = ctx.createOscillator();
                const gain = ctx.createGain();
                osc.type = 'sine';
                osc.frequency.setValueAtTime(660, ctx.currentTime);
                osc.frequency.exponentialRampToValueAtTime(880, ctx.currentTime + 0.09);
                gain.gain.setValueAtTime(0.08, ctx.currentTime);
                gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.22);
                osc.connect(gain);
                gain.connect(ctx.destination);
                osc.start();
                osc.stop(ctx.currentTime + 0.23);
            } catch (e) { /* bỏ qua nếu trình duyệt chặn autoplay */ }
        }

        function escapeHtml(text) {
            if (!text) return '';
            const div = document.createElement('div');
            div.textContent = text;
            return div.innerHTML;
        }

        function setWsStatus(status) {
            if (!el.wsStatusPill || !el.wsStatusText) return;
            el.wsStatusPill.classList.remove('connected', 'disconnected');
            if (status === 'connected') {
                el.wsStatusPill.classList.add('connected');
                el.wsStatusText.textContent = state.latencyMs != null
                    ? `Đã kết nối WS • ${state.latencyMs} ms`
                    : 'Đã kết nối WebSocket';
                if (el.reconnectBtn) el.reconnectBtn.classList.add('d-none');
            } else if (status === 'disconnected') {
                el.wsStatusPill.classList.add('disconnected');
                el.wsStatusText.textContent = 'Mất kết nối';
                if (el.reconnectBtn) el.reconnectBtn.classList.remove('d-none');
            } else {
                el.wsStatusText.textContent = 'Đang kết nối...';
                if (el.reconnectBtn) el.reconnectBtn.classList.add('d-none');
            }
        }

        function showToast(title, body) {
            if (!el.toastContainer) return;
            const toast = document.createElement('div');
            toast.className = 'chat-toast';
            toast.innerHTML = `
                <div class="d-flex justify-content-between align-items-center mb-1">
                    <strong class="text-primary small"><i class="bi bi-bell-fill me-1"></i>${escapeHtml(title)}</strong>
                    <button type="button" class="btn-close" style="font-size: 0.65rem;"></button>
                </div>
                <div class="small text-dark">${escapeHtml(body)}</div>
            `;
            toast.querySelector('.btn-close').addEventListener('click', () => toast.remove());
            el.toastContainer.appendChild(toast);
            setTimeout(() => {
                if (toast.parentNode) toast.remove();
            }, 5000);
        }

        function statusLabel(status) {
            if (status === 'OPEN') return { text: 'Chờ hỗ trợ', cls: 'bg-warning text-dark' };
            if (status === 'IN_PROGRESS') return { text: 'Đang hỗ trợ', cls: 'bg-primary text-white' };
            return { text: 'Đã giải quyết', cls: 'bg-success text-white' };
        }

        // ==================== API LOADERS ====================
        async function loadConversations() {
            try {
                const res = await fetch('/api/chat/conversations', { credentials: 'same-origin' });
                if (!res.ok) return;
                state.conversations = await res.json();
                renderConversationList();

                if (!state.activeConversationId && state.conversations.length > 0) {
                    selectConversation(state.conversations[0].id);
                } else if (state.activeConversationId) {
                    updateChatHeader();
                }
            } catch (err) {
                console.error('Lỗi tải danh sách hội thoại:', err);
            }
        }

        async function loadMessages(conversationId) {
            if (!el.chatMessages) return;
            el.chatMessages.innerHTML = '<div class="text-center text-muted py-4"><div class="spinner-border spinner-border-sm text-primary me-2"></div>Đang tải lịch sử trò chuyện...</div>';
            try {
                const res = await fetch(`/api/chat/conversations/${conversationId}/messages`, { credentials: 'same-origin' });
                if (!res.ok) {
                    el.chatMessages.innerHTML = '<div class="alert alert-danger m-3">Bạn không có quyền xem cuộc hội thoại này.</div>';
                    return;
                }
                const messages = await res.json();
                el.chatMessages.innerHTML = '';
                if (messages.length === 0) {
                    el.chatMessages.innerHTML = '<div class="text-center text-muted my-auto py-5"><i class="bi bi-chat-dots fs-1 d-block mb-2 text-primary opacity-50"></i>Hãy gửi tin nhắn đầu tiên để bắt đầu cuộc trò chuyện!</div>';
                } else {
                    messages.forEach(appendMessageToDom);
                    scrollToBottom();
                }
                markConversationRead(conversationId);
            } catch (err) {
                console.error('Lỗi tải tin nhắn:', err);
            }
        }

        function renderConversationList() {
            if (!el.convList) return;
            const filtered = state.conversations.filter(c => {
                if (state.filterTab === 'OPEN' && c.status === 'RESOLVED') return false;
                if (state.filterTab === 'RESOLVED' && c.status !== 'RESOLVED') return false;
                if (state.filterTab === 'UNASSIGNED' && c.staffId != null) return false;
                if (state.searchQuery) {
                    const q = state.searchQuery.toLowerCase();
                    const hay = `${c.customerFullName || ''} ${c.subject || ''} ${c.lastMessage || ''}`.toLowerCase();
                    return hay.includes(q);
                }
                return true;
            });

            if (filtered.length === 0) {
                el.convList.innerHTML = '<div class="text-center text-muted small py-4">Không có cuộc hội thoại nào.</div>';
                return;
            }

            el.convList.innerHTML = filtered.map(c => {
                const isStaffView = state.currentRole === 'STAFF' || state.currentRole === 'ADMIN';
                const displayName = isStaffView ? c.customerFullName : c.subject;
                const avatarText = isStaffView ? c.customerInitials : (c.staffInitials || 'CS');
                const avatarColor = isStaffView ? c.customerAvatarColor : (c.staffAvatarColor || '#2563EB');
                const isOnline = isStaffView ? c.customerOnline : c.staffOnline;
                const activeCls = Number(c.id) === Number(state.activeConversationId) ? 'active' : '';
                const badge = c.unreadCount > 0 ? `<span class="unread-badge">${c.unreadCount}</span>` : '';
                const st = statusLabel(c.status);

                return `
                    <div class="conversation-item ${activeCls}" data-conv-id="${c.id}">
                        <div class="avatar-circle" style="background-color: ${escapeHtml(avatarColor)};">
                            ${escapeHtml(avatarText)}
                            <span class="online-dot ${isOnline ? 'online' : ''}" data-user-dot="${escapeHtml(isStaffView ? c.customerUsername : (c.staffUsername || ''))}"></span>
                        </div>
                        <div class="conversation-preview">
                            <div class="d-flex justify-content-between align-items-center gap-1">
                                <span class="conversation-title">${escapeHtml(displayName)}</span>
                                <span class="text-muted" style="font-size: 0.72rem; flex-shrink: 0;">${escapeHtml(c.lastMessageTime || '')}</span>
                            </div>
                            <div class="d-flex justify-content-between align-items-center gap-2 mt-1">
                                <span class="conversation-snippet">${escapeHtml(c.lastMessage || '')}</span>
                                ${badge}
                            </div>
                            <div class="mt-1">
                                <span class="badge ${st.cls}" style="font-size: 0.67rem;">${st.text}</span>
                                ${isStaffView ? `<span class="text-muted ms-1" style="font-size: 0.7rem;">${escapeHtml(c.subject)}</span>` : ''}
                            </div>
                        </div>
                    </div>
                `;
            }).join('');

            el.convList.querySelectorAll('.conversation-item').forEach(item => {
                item.addEventListener('click', () => {
                    const convId = Number(item.getAttribute('data-conv-id'));
                    selectConversation(convId);
                });
            });
        }

        function updateChatHeader() {
            const conv = state.conversations.find(c => Number(c.id) === Number(state.activeConversationId));
            if (!conv) return;

            const isStaffView = state.currentRole === 'STAFF' || state.currentRole === 'ADMIN';
            if (el.headerName) {
                el.headerName.textContent = isStaffView ? conv.customerFullName : conv.subject;
            }
            if (el.headerSubtitle) {
                if (isStaffView) {
                    const onlineTxt = conv.customerOnline ? 'Đang trực tuyến' : 'Ngoại tuyến';
                    el.headerSubtitle.textContent = `${onlineTxt} • ${conv.subject}`;
                } else {
                    const staffTxt = conv.staffFullName
                        ? `Nhân viên hỗ trợ: ${conv.staffFullName} (${conv.staffOnline ? 'Đang trực tuyến' : 'Ngoại tuyến'})`
                        : 'Đang kết nối với bộ phận hỗ trợ khách hàng';
                    el.headerSubtitle.textContent = staffTxt;
                }
            }
            if (el.headerAvatar) {
                el.headerAvatar.style.backgroundColor = isStaffView ? conv.customerAvatarColor : (conv.staffAvatarColor || '#2563EB');
                el.headerAvatar.firstChild.textContent = isStaffView ? conv.customerInitials : (conv.staffInitials || 'CS');
            }
            if (el.headerOnlineDot) {
                const online = isStaffView ? conv.customerOnline : conv.staffOnline;
                el.headerOnlineDot.classList.toggle('online', Boolean(online));
            }
            if (el.headerStatusBadge) {
                const st = statusLabel(conv.status);
                el.headerStatusBadge.className = `badge ${st.cls}`;
                el.headerStatusBadge.textContent = st.text;
            }
            if (el.statusActionBtn) {
                if (conv.status === 'RESOLVED') {
                    el.statusActionBtn.innerHTML = '<i class="bi bi-arrow-counterclockwise me-1"></i>Mở lại';
                    el.statusActionBtn.dataset.nextStatus = 'IN_PROGRESS';
                } else {
                    el.statusActionBtn.innerHTML = '<i class="bi bi-check2-circle me-1"></i>Đánh dấu đã xong';
                    el.statusActionBtn.dataset.nextStatus = 'RESOLVED';
                }
            }

            // Cập nhật Right Customer Info Drawer (nếu có trên giao diện Staff)
            if (el.infoAvatar) {
                el.infoAvatar.style.backgroundColor = conv.customerAvatarColor || '#2563EB';
                el.infoAvatar.textContent = conv.customerInitials || 'KH';
            }
            if (el.infoName) el.infoName.textContent = conv.customerFullName || '---';
            if (el.infoEmail) el.infoEmail.textContent = conv.customerEmail || '---';
            if (el.infoOnlineText) {
                el.infoOnlineText.innerHTML = conv.customerOnline
                    ? '<span class="badge bg-success-subtle text-success rounded-pill"><i class="bi bi-circle-fill me-1" style="font-size:0.5rem;"></i>Đang trực tuyến</span>'
                    : '<span class="badge bg-secondary-subtle text-secondary rounded-pill"><i class="bi bi-circle-fill me-1" style="font-size:0.5rem;"></i>Ngoại tuyến</span>';
            }
            if (el.infoSubject) el.infoSubject.textContent = conv.subject || '---';
            if (el.infoStaff) el.infoStaff.textContent = conv.staffFullName || 'Chưa phân công';
            if (el.infoTotalMsg) el.infoTotalMsg.textContent = `${conv.totalMessages || 0} tin nhắn`;

            // Hiện nút "Tiếp nhận" cho nhân viên khi hội thoại chưa có người phụ trách
            if (el.claimBtn) {
                el.claimBtn.classList.toggle('d-none', Boolean(conv.staffId));
            }
            // Hiện khung đánh giá CSAT cho khách hàng khi hội thoại đã RESOLVED và chưa đánh giá
            if (el.csatBanner && state.currentRole === 'CUSTOMER') {
                const shouldShow = conv.status === 'RESOLVED' && !conv.rating;
                el.csatBanner.classList.toggle('d-none', !shouldShow);
            }
        }

        function appendMessageToDom(msg) {
            if (!el.chatMessages) return;
            // Xóa màn hình trống nếu có
            const emptyHint = el.chatMessages.querySelector('.bi-chat-dots');
            if (emptyHint) el.chatMessages.innerHTML = '';

            // Tránh render trùng lặp tin nhắn cùng ID
            if (msg.id && el.chatMessages.querySelector(`[data-msg-id="${msg.id}"]`)) {
                return;
            }

            const row = document.createElement('div');
            if (msg.id) row.setAttribute('data-msg-id', msg.id);

            if (msg.messageType === 'SYSTEM') {
                row.className = 'message-row system-msg';
                row.innerHTML = `<div class="system-pill">${escapeHtml(msg.content)} • ${escapeHtml(msg.timeFormatted || '')}</div>`;
            } else {
                const isMine = msg.senderUsername === state.currentUsername;
                row.className = `message-row ${isMine ? 'mine' : 'theirs'}`;
                const statusTxt = msg.status === 'READ'
                    ? '<i class="bi bi-check2-all text-primary"></i> Đã đọc'
                    : '<i class="bi bi-check2"></i> Đã gửi';

                row.innerHTML = `
                    <div class="avatar-circle avatar-sm" style="background-color: ${escapeHtml(msg.senderAvatarColor || '#2563EB')};" title="${escapeHtml(msg.senderFullName)}">
                        ${escapeHtml(msg.senderInitials || 'U')}
                    </div>
                    <div>
                        ${!isMine ? `<div class="small fw-semibold text-muted mb-1">${escapeHtml(msg.senderFullName)}</div>` : ''}
                        <div class="message-bubble">${escapeHtml(msg.content)}</div>
                        <div class="message-meta">
                            <span>${escapeHtml(msg.timeFormatted || '')}</span>
                            ${isMine ? `<span class="msg-status-label" data-sender-status="true">${statusTxt}</span>` : ''}
                        </div>
                    </div>
                `;
            }
            el.chatMessages.appendChild(row);
        }

        function scrollToBottom() {
            if (el.chatMessages) {
                el.chatMessages.scrollTop = el.chatMessages.scrollHeight;
            }
        }

        function selectConversation(conversationId) {
            state.activeConversationId = Number(conversationId);
            const conv = state.conversations.find(c => Number(c.id) === Number(conversationId));
            if (conv) conv.unreadCount = 0;

            renderConversationList();
            updateChatHeader();
            loadMessages(state.activeConversationId);
            subscribeToActiveConversation();
        }

        function markConversationRead(conversationId) {
            if (!conversationId) return;
            if (state.connected && state.stompClient) {
                state.stompClient.send('/app/chat.read', {}, JSON.stringify({ conversationId: conversationId }));
            } else {
                fetch(`/api/chat/conversations/${conversationId}/read`, { method: 'POST', credentials: 'same-origin' }).catch(() => {});
            }
        }

        // ==================== WEBSOCKET STOMP ====================
        function connectWebSocket() {
            if (state.reconnectTimer) {
                clearTimeout(state.reconnectTimer);
                state.reconnectTimer = null;
            }
            setWsStatus('connecting');

            const socket = new SockJS('/ws');
            const stompClient = Stomp.over(socket);
            stompClient.debug = null; // Tắt log debug ồn trên console
            state.stompClient = stompClient;

            stompClient.connect({}, function () {
                state.connected = true;
                setWsStatus('connected');
                logWsFrame('SYS', 'CONNECTED', '/ws (SockJS + STOMP)', { user: state.currentUsername, role: state.currentRole });

                // 0. Đăng ký kênh PONG để đo độ trễ WebSocket (RTT latency ms)
                stompClient.subscribe('/user/queue/pong', function (frame) {
                    const p = JSON.parse(frame.body);
                    const rtt = Math.max(1, Date.now() - Number(p.sentAt));
                    state.latencyMs = rtt;
                    setWsStatus('connected');
                    if (el.inspectorLatency) el.inspectorLatency.textContent = `${rtt} ms`;
                    logWsFrame('IN', 'PONG', '/user/queue/pong', { rttMs: rtt });
                });
                sendPing();
                if (state.pingInterval) clearInterval(state.pingInterval);
                state.pingInterval = setInterval(sendPing, 15000);

                // 1. Đăng ký kênh trạng thái Online/Offline
                stompClient.subscribe('/topic/presence', function (frame) {
                    const evt = JSON.parse(frame.body);
                    logWsFrame('IN', 'MESSAGE', '/topic/presence', evt);
                    state.conversations.forEach(c => {
                        if (c.customerUsername === evt.username) c.customerOnline = evt.online;
                        if (c.staffUsername === evt.username) c.staffOnline = evt.online;
                    });
                    renderConversationList();
                    updateChatHeader();
                });

                // 2. Đăng ký kênh lỗi cá nhân
                stompClient.subscribe('/user/queue/errors', function (frame) {
                    const err = JSON.parse(frame.body);
                    showToast('Không thể gửi tin nhắn', err.message || 'Đã xảy ra lỗi.');
                });

                // 3. Đăng ký kênh thông báo theo vai trò
                if (state.currentRole === 'STAFF' || state.currentRole === 'ADMIN') {
                    stompClient.subscribe('/topic/staff.notifications', function (frame) {
                        const msg = JSON.parse(frame.body);
                        handleIncomingNotification(msg);
                    });
                    stompClient.subscribe('/topic/staff.conversations', function () {
                        loadConversations();
                    });
                } else {
                    stompClient.subscribe('/user/queue/notifications', function (frame) {
                        const msg = JSON.parse(frame.body);
                        handleIncomingNotification(msg);
                    });
                }

                // 4. Đăng ký kênh của cuộc hội thoại đang mở
                subscribeToActiveConversation();
            }, function () {
                state.connected = false;
                setWsStatus('disconnected');
                // Tự động kết nối lại sau 4 giây
                state.reconnectTimer = setTimeout(connectWebSocket, 4000);
            });
        }

        function subscribeToActiveConversation() {
            if (!state.connected || !state.stompClient || !state.activeConversationId) return;

            if (state.activeConvSub) {
                state.activeConvSub.unsubscribe();
                state.activeConvSub = null;
            }
            if (state.activeReadSub) {
                state.activeReadSub.unsubscribe();
                state.activeReadSub = null;
            }
            if (state.activeTypingSub) {
                state.activeTypingSub.unsubscribe();
                state.activeTypingSub = null;
            }
            if (state.activeStatusSub) {
                state.activeStatusSub.unsubscribe();
                state.activeStatusSub = null;
            }
            if (el.typingBar) el.typingBar.classList.add('d-none');

            const convId = state.activeConversationId;
            logWsFrame('SYS', 'SUBSCRIBE', `/topic/conversation.${convId}`, { read: true, typing: true, status: true });

            state.activeConvSub = state.stompClient.subscribe(`/topic/conversation.${convId}`, function (frame) {
                const msg = JSON.parse(frame.body);
                logWsFrame('IN', 'MESSAGE', `/topic/conversation.${convId}`, { id: msg.id, from: msg.senderUsername, content: msg.content });
                if (el.typingBar) el.typingBar.classList.add('d-none');
                appendMessageToDom(msg);
                scrollToBottom();

                // Cập nhật snippet của cuộc hội thoại hiện tại
                const conv = state.conversations.find(c => Number(c.id) === Number(convId));
                if (conv) {
                    conv.lastMessage = msg.content;
                    conv.lastMessageTime = msg.timeFormatted;
                    renderConversationList();
                }

                if (msg.senderUsername !== state.currentUsername) {
                    playNotificationChime();
                    markConversationRead(convId);
                }
            });

            state.activeReadSub = state.stompClient.subscribe(`/topic/conversation.${convId}.read`, function (frame) {
                const payload = JSON.parse(frame.body);
                if (payload.readerUsername !== state.currentUsername && el.chatMessages) {
                    el.chatMessages.querySelectorAll('[data-sender-status="true"]').forEach(span => {
                        span.innerHTML = '<i class="bi bi-check2-all text-primary"></i> Đã đọc';
                    });
                }
            });

            state.activeTypingSub = state.stompClient.subscribe(`/topic/conversation.${convId}.typing`, function (frame) {
                const payload = JSON.parse(frame.body);
                if (!el.typingBar || !el.typingText) return;
                if (payload.username === state.currentUsername) return;
                if (payload.typing) {
                    el.typingText.textContent = `${payload.fullName || payload.username} đang nhập...`;
                    el.typingBar.classList.remove('d-none');
                    if (state.hideTypingTimer) clearTimeout(state.hideTypingTimer);
                    state.hideTypingTimer = setTimeout(() => {
                        el.typingBar.classList.add('d-none');
                    }, 3000);
                } else {
                    el.typingBar.classList.add('d-none');
                }
            });

            state.activeStatusSub = state.stompClient.subscribe(`/topic/conversation.${convId}.status`, function (frame) {
                const payload = JSON.parse(frame.body);
                logWsFrame('IN', 'STATUS', `/topic/conversation.${convId}.status`, payload);
                loadConversations();
            });
        }

        function handleIncomingNotification(msg) {
            const isFromOther = msg.senderUsername !== state.currentUsername;
            const isOtherConv = Number(msg.conversationId) !== Number(state.activeConversationId);

            if (isFromOther && isOtherConv) {
                playNotificationChime();
                showToast(`Tin nhắn mới từ ${msg.senderFullName}`, msg.content);
            } else if (isFromOther && document.hidden) {
                playNotificationChime();
                showToast(`Tin nhắn mới từ ${msg.senderFullName}`, msg.content);
            }
            loadConversations();
        }

        function sendMessage(e) {
            e.preventDefault();
            if (!el.messageInput || !state.activeConversationId) return;
            const content = el.messageInput.value.trim();
            if (!content) return;

            if (!state.connected || !state.stompClient) {
                showToast('Chưa kết nối WebSocket', 'Đang thử kết nối lại máy chủ, vui lòng chờ giây lát.');
                connectWebSocket();
                return;
            }

            const sendPayload = {
                conversationId: state.activeConversationId,
                content: content
            };
            state.stompClient.send('/app/chat.send', {}, JSON.stringify(sendPayload));
            logWsFrame('OUT', 'SEND', '/app/chat.send', sendPayload);
            el.messageInput.value = '';
            el.messageInput.focus();
        }

        // ==================== EVENT BINDINGS ====================
        if (el.chatForm) {
            el.chatForm.addEventListener('submit', sendMessage);
        }

        if (el.reconnectBtn) {
            el.reconnectBtn.addEventListener('click', connectWebSocket);
        }

        if (el.searchInput) {
            el.searchInput.addEventListener('input', function () {
                state.searchQuery = this.value.trim();
                renderConversationList();
            });
        }

        // Quick reply chips
        document.querySelectorAll('.quick-reply-chip').forEach(btn => {
            btn.addEventListener('click', function () {
                if (!el.messageInput) return;
                const text = this.getAttribute('data-reply') || this.textContent.trim();
                el.messageInput.value = text;
                el.messageInput.focus();
            });
        });

        // Emoji Picker toggle & insert
        if (el.emojiToggleBtn && el.emojiPopover) {
            el.emojiToggleBtn.addEventListener('click', function (e) {
                e.stopPropagation();
                el.emojiPopover.classList.toggle('d-none');
            });
            el.emojiPopover.querySelectorAll('.emoji-btn').forEach(btn => {
                btn.addEventListener('click', function () {
                    if (!el.messageInput) return;
                    el.messageInput.value += this.textContent;
                    el.messageInput.focus();
                    el.emojiPopover.classList.add('d-none');
                });
            });
            document.addEventListener('click', function (e) {
                if (!el.emojiPopover.contains(e.target) && e.target !== el.emojiToggleBtn) {
                    el.emojiPopover.classList.add('d-none');
                }
            });
        }

        // Sound notification toggle
        if (el.soundToggleBtn) {
            el.soundToggleBtn.addEventListener('click', function () {
                state.soundEnabled = !state.soundEnabled;
                const icon = this.querySelector('i');
                if (icon) icon.className = state.soundEnabled ? 'bi bi-volume-up-fill' : 'bi bi-volume-mute-fill';
                this.setAttribute('title', state.soundEnabled ? 'Tắt âm thanh thông báo' : 'Bật âm thanh thông báo');
                showToast('Âm thanh thông báo', state.soundEnabled ? 'Đã bật âm thanh khi có tin nhắn mới.' : 'Đã tắt âm thanh thông báo.');
            });
        }

        // Gửi sự kiện đang nhập (Typing Indicator) qua WebSocket
        if (el.messageInput) {
            el.messageInput.addEventListener('input', function () {
                if (!state.connected || !state.stompClient || !state.activeConversationId) return;
                if (!state.typingTimer) {
                    state.stompClient.send('/app/chat.typing', {}, JSON.stringify({
                        conversationId: state.activeConversationId,
                        typing: true
                    }));
                }
                clearTimeout(state.typingTimer);
                state.typingTimer = setTimeout(() => {
                    state.typingTimer = null;
                    if (state.connected && state.stompClient && state.activeConversationId) {
                        state.stompClient.send('/app/chat.typing', {}, JSON.stringify({
                            conversationId: state.activeConversationId,
                            typing: false
                        }));
                    }
                }, 1500);
            });
        }

        document.querySelectorAll('.conversation-tab').forEach(tab => {
            tab.addEventListener('click', function () {
                document.querySelectorAll('.conversation-tab').forEach(t => t.classList.remove('active'));
                this.classList.add('active');
                state.filterTab = this.getAttribute('data-filter') || 'ALL';
                renderConversationList();
            });
        });

        if (el.statusActionBtn) {
            el.statusActionBtn.addEventListener('click', async function () {
                if (!state.activeConversationId) return;
                const nextStatus = this.dataset.nextStatus || 'RESOLVED';
                const res = await fetch(`/api/chat/conversations/${state.activeConversationId}/status`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'same-origin',
                    body: JSON.stringify({ status: nextStatus })
                });
                if (res.ok) {
                    showToast('Đã cập nhật trạng thái', nextStatus === 'RESOLVED' ? 'Cuộc hội thoại đã được đánh dấu hoàn tất.' : 'Cuộc hội thoại đã được mở lại.');
                    loadConversations();
                }
            });
        }

        if (el.newConvForm) {
            el.newConvForm.addEventListener('submit', async function (e) {
                e.preventDefault();
                const subject = el.newConvSubject ? el.newConvSubject.value.trim() : '';
                const res = await fetch('/api/chat/conversations', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'same-origin',
                    body: JSON.stringify({ subject: subject || 'Yêu cầu hỗ trợ mới' })
                });
                if (res.ok) {
                    const created = await res.json();
                    if (el.newConvSubject) el.newConvSubject.value = '';
                    const modalEl = document.getElementById('newConversationModal');
                    if (modalEl && window.bootstrap) {
                        const modal = bootstrap.Modal.getInstance(modalEl);
                        if (modal) modal.hide();
                    }
                    await loadConversations();
                    selectConversation(created.id);
                    showToast('Đã tạo hội thoại mới', created.subject);
                }
            });
        }

        // Toggle Live STOMP Protocol Inspector
        if (el.inspectorToggleBtn && el.inspectorPanel) {
            el.inspectorToggleBtn.addEventListener('click', function () {
                el.inspectorPanel.classList.toggle('d-none');
                this.classList.toggle('active');
            });
        }
        if (el.inspectorClearBtn && el.inspectorLog) {
            el.inspectorClearBtn.addEventListener('click', function () {
                el.inspectorLog.innerHTML = '';
            });
        }
        if (el.inspectorPingBtn) {
            el.inspectorPingBtn.addEventListener('click', sendPing);
        }

        // Staff tiếp nhận hội thoại (gửi system join event qua WebSocket)
        if (el.claimBtn) {
            el.claimBtn.addEventListener('click', async function () {
                if (!state.activeConversationId) return;
                const res = await fetch(`/api/chat/conversations/${state.activeConversationId}/assign`, {
                    method: 'POST',
                    credentials: 'same-origin'
                });
                if (res.ok) {
                    showToast('Đã tiếp nhận hội thoại', 'Thông báo tham gia đã được gửi tới khách hàng qua WebSocket.');
                    loadConversations();
                }
            });
        }

        // Customer CSAT 1-5 sao
        document.querySelectorAll('.csat-star-btn').forEach(btn => {
            btn.addEventListener('click', function () {
                state.selectedRating = Number(this.getAttribute('data-star'));
                document.querySelectorAll('.csat-star-btn').forEach(b => {
                    b.classList.toggle('active', Number(b.getAttribute('data-star')) <= state.selectedRating);
                });
            });
        });

        if (el.csatSubmitBtn) {
            el.csatSubmitBtn.addEventListener('click', async function () {
                if (!state.activeConversationId) return;
                const comment = el.csatComment ? el.csatComment.value.trim() : '';
                const res = await fetch(`/api/chat/conversations/${state.activeConversationId}/rate`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'same-origin',
                    body: JSON.stringify({ rating: state.selectedRating, comment: comment })
                });
                if (res.ok) {
                    if (el.csatBanner) el.csatBanner.classList.add('d-none');
                    showToast('Cảm ơn đánh giá của bạn!', `Bạn đã đánh giá ${state.selectedRating}/5 sao.`);
                    loadConversations();
                }
            });
        }

        // Khởi chạy ban đầu
        loadConversations().then(() => {
            if (state.activeConversationId) {
                loadMessages(state.activeConversationId);
            }
            connectWebSocket();
        });
    };
})();
