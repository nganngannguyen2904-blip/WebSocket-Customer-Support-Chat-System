/**
 * Floating Live WebSocket Chat Widget trên trang Cửa hàng TechGear (/shop).
 * Kết nối trực tiếp SockJS + STOMP tới /ws (cùng backend WebSocket với /customer/chat và /staff/chat).
 */
(function () {
    'use strict';

    window.ShopChatWidget = function (config) {
        const state = {
            loggedIn: Boolean(config.loggedIn),
            username: config.username || '',
            conversationId: config.conversationId ? Number(config.conversationId) : null,
            stompClient: null,
            connected: false,
            convSub: null,
            typingSub: null,
            isOpen: false,
            unreadCount: 0,
            typingTimer: null,
            hideTypingTimer: null
        };

        const el = {
            launcher: document.getElementById('floatingChatLauncher'),
            badge: document.getElementById('floatingUnreadBadge'),
            box: document.getElementById('floatingChatBox'),
            closeBtn: document.getElementById('floatingChatClose'),
            wsStatus: document.getElementById('widgetWsStatus'),
            messages: document.getElementById('widgetMessages'),
            typing: document.getElementById('widgetTyping'),
            form: document.getElementById('widgetChatForm'),
            input: document.getElementById('widgetMessageInput')
        };

        function esc(str) {
            const d = document.createElement('div');
            d.textContent = str || '';
            return d.innerHTML;
        }

        function setOpen(open) {
            state.isOpen = open;
            if (el.box) el.box.classList.toggle('d-none', !open);
            if (open) {
                state.unreadCount = 0;
                updateBadge();
                if (el.input) el.input.focus();
                scrollBottom();
            }
        }

        function updateBadge() {
            if (!el.badge) return;
            if (state.unreadCount > 0 && !state.isOpen) {
                el.badge.textContent = state.unreadCount;
                el.badge.classList.remove('d-none');
            } else {
                el.badge.classList.add('d-none');
            }
        }

        function scrollBottom() {
            if (el.messages) el.messages.scrollTop = el.messages.scrollHeight;
        }

        function appendMsg(msg) {
            if (!el.messages) return;
            if (msg.id && el.messages.querySelector(`[data-wmsg-id="${msg.id}"]`)) return;

            const div = document.createElement('div');
            if (msg.id) div.setAttribute('data-wmsg-id', msg.id);

            if (msg.messageType === 'SYSTEM') {
                div.className = 'floating-msg system';
                div.textContent = msg.content;
            } else {
                const isMine = msg.senderUsername === state.username;
                div.className = `floating-msg ${isMine ? 'mine' : 'theirs'}`;
                div.innerHTML = `
                    ${!isMine ? `<div class="fw-bold mb-1" style="font-size:0.72rem;color:#2563EB;">${esc(msg.senderFullName)}</div>` : ''}
                    <div>${esc(msg.content)}</div>
                    <span class="floating-msg-time">${esc(msg.timeFormatted || '')}</span>
                `;
            }
            el.messages.appendChild(div);
            scrollBottom();
        }

        async function ensureConversation(subjectIfCreate) {
            if (state.conversationId) return state.conversationId;
            const res = await fetch('/api/chat/conversations', { credentials: 'same-origin' });
            if (res.ok) {
                const list = await res.json();
                if (list.length > 0) {
                    state.conversationId = Number(list[0].id);
                    return state.conversationId;
                }
            }
            const createdRes = await fetch('/api/chat/conversations', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                credentials: 'same-origin',
                body: JSON.stringify({ subject: subjectIfCreate || 'Tư vấn mua hàng TechGear' })
            });
            if (createdRes.ok) {
                const created = await createdRes.json();
                state.conversationId = Number(created.id);
                return state.conversationId;
            }
            return null;
        }

        async function loadHistory() {
            if (!state.conversationId || !el.messages) return;
            const res = await fetch(`/api/chat/conversations/${state.conversationId}/messages`, { credentials: 'same-origin' });
            if (!res.ok) return;
            const msgs = await res.json();
            el.messages.innerHTML = '';
            if (msgs.length === 0) {
                appendMsg({ messageType: 'SYSTEM', content: 'Xin chào! Hãy đặt câu hỏi, nhân viên CSKH sẽ phản hồi ngay.' });
            } else {
                msgs.forEach(appendMsg);
            }
        }

        function subscribeConversation() {
            if (!state.connected || !state.stompClient || !state.conversationId) return;
            if (state.convSub) state.convSub.unsubscribe();
            if (state.typingSub) state.typingSub.unsubscribe();

            state.convSub = state.stompClient.subscribe(`/topic/conversation.${state.conversationId}`, function (frame) {
                const msg = JSON.parse(frame.body);
                if (el.typing) el.typing.classList.add('d-none');
                appendMsg(msg);
                if (msg.senderUsername !== state.username && !state.isOpen) {
                    state.unreadCount++;
                    updateBadge();
                }
            });

            state.typingSub = state.stompClient.subscribe(`/topic/conversation.${state.conversationId}.typing`, function (frame) {
                const p = JSON.parse(frame.body);
                if (!el.typing || p.username === state.username) return;
                if (p.typing) {
                    el.typing.textContent = `${p.fullName || 'Nhân viên'} đang nhập...`;
                    el.typing.classList.remove('d-none');
                    clearTimeout(state.hideTypingTimer);
                    state.hideTypingTimer = setTimeout(() => el.typing.classList.add('d-none'), 3000);
                } else {
                    el.typing.classList.add('d-none');
                }
            });
        }

        function connectWs() {
            if (!state.loggedIn) return;
            const socket = new SockJS('/ws');
            const client = Stomp.over(socket);
            client.debug = null;
            state.stompClient = client;

            client.connect({}, async function () {
                state.connected = true;
                if (el.wsStatus) el.wsStatus.innerHTML = '<span class="rounded-circle bg-success d-inline-block me-1" style="width:8px;height:8px;"></span>Đã kết nối WebSocket • Phản hồi tức thì';
                await ensureConversation();
                await loadHistory();
                subscribeConversation();
            }, function () {
                state.connected = false;
                if (el.wsStatus) el.wsStatus.innerHTML = '<span class="rounded-circle bg-warning d-inline-block me-1" style="width:8px;height:8px;"></span>Đang kết nối lại...';
                setTimeout(connectWs, 4000);
            });
        }

        // Hỏi tư vấn trực tiếp từ thẻ sản phẩm
        window.askAboutProduct = async function (productName, priceText) {
            setOpen(true);
            if (!state.loggedIn) return;
            await ensureConversation(`Tư vấn: ${productName}`);
            if (state.connected && state.stompClient && state.conversationId) {
                subscribeConversation();
                const content = `Xin chào shop, mình muốn hỏi tư vấn về sản phẩm "${productName}" (${priceText}) ạ!`;
                state.stompClient.send('/app/chat.send', {}, JSON.stringify({
                    conversationId: state.conversationId,
                    content: content
                }));
            }
        };

        if (el.launcher) el.launcher.addEventListener('click', () => setOpen(!state.isOpen));
        if (el.closeBtn) el.closeBtn.addEventListener('click', () => setOpen(false));

        if (el.form && state.loggedIn) {
            el.form.addEventListener('submit', async function (e) {
                e.preventDefault();
                const text = el.input ? el.input.value.trim() : '';
                if (!text) return;
                await ensureConversation();
                if (state.connected && state.stompClient && state.conversationId) {
                    subscribeConversation();
                    state.stompClient.send('/app/chat.send', {}, JSON.stringify({
                        conversationId: state.conversationId,
                        content: text
                    }));
                    el.input.value = '';
                }
            });
        }

        if (el.input && state.loggedIn) {
            el.input.addEventListener('input', function () {
                if (!state.connected || !state.stompClient || !state.conversationId) return;
                if (!state.typingTimer) {
                    state.stompClient.send('/app/chat.typing', {}, JSON.stringify({
                        conversationId: state.conversationId,
                        typing: true
                    }));
                }
                clearTimeout(state.typingTimer);
                state.typingTimer = setTimeout(() => {
                    state.typingTimer = null;
                    if (state.connected && state.stompClient && state.conversationId) {
                        state.stompClient.send('/app/chat.typing', {}, JSON.stringify({
                            conversationId: state.conversationId,
                            typing: false
                        }));
                    }
                }, 1400);
            });
        }

        connectWs();
    };
})();
