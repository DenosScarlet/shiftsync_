import { Client } from '@stomp/stompjs';
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { ensureFreshToken, errorText, getAccessToken, request } from '../../api.js';
import { fmtTime } from '../../time.js';

const PAGE = 50;

function wsUrl() {
  const proto = window.location.protocol === 'https:' ? 'wss' : 'ws';
  return `${proto}://${window.location.host}/ws`;
}

const STATUS_LABELS = { connecting: 'Подключение…', connected: 'Онлайн', offline: 'Нет связи, переподключаемся…' };

export default function ChatTab({ groupId, me, onRead }) {
  const [messages, setMessages] = useState([]);
  const [hasMore, setHasMore] = useState(false);
  const [status, setStatus] = useState('connecting');
  const [error, setError] = useState('');
  const [text, setText] = useState('');

  const clientRef = useRef(null);
  const listRef = useRef(null);
  const stickToBottom = useRef(true);
  const scrollFix = useRef(null); // при подгрузке старых сообщений сохраняем положение прокрутки
  const lastReadRef = useRef(0);

  const merge = useCallback((incoming) => {
    setMessages((prev) => {
      const byId = new Map(prev.map((m) => [m.id, m]));
      incoming.forEach((m) => byId.set(m.id, m));
      return [...byId.values()].sort((a, b) => a.id - b.id);
    });
  }, []);

  const loadLatest = useCallback(
    async (initial) => {
      try {
        // сервер отдаёт от новых к старым — порядок наведёт merge
        const page = await request(`/api/groups/${groupId}/chat/messages?limit=${PAGE}`);
        merge(page);
        if (initial) setHasMore(page.length === PAGE);
      } catch (e) {
        setError(errorText(e));
      }
    },
    [groupId, merge]
  );

  async function loadOlder() {
    if (messages.length === 0) return;
    try {
      const el = listRef.current;
      scrollFix.current = el ? el.scrollHeight : null;
      stickToBottom.current = false;
      const page = await request(`/api/groups/${groupId}/chat/messages?limit=${PAGE}&before=${messages[0].id}`);
      merge(page);
      setHasMore(page.length === PAGE);
    } catch (e) {
      scrollFix.current = null;
      setError(errorText(e));
    }
  }

  // Подключение к WebSocket (STOMP). Своё переподключение: перед каждой попыткой берём свежий токен.
  useEffect(() => {
    let stopped = false;
    let client = null;
    let timer = null;

    async function connect() {
      if (stopped) return;
      clearTimeout(timer);
      if (client) {
        const old = client;
        client = null;
        try {
          await old.deactivate();
        } catch {
          // старое соединение уже закрыто
        }
      }
      setStatus('connecting');
      try {
        await ensureFreshToken();
      } catch {
        // попробуем с тем, что есть
      }
      if (stopped) return;

      const c = new Client({
        brokerURL: wsUrl(),
        connectHeaders: { Authorization: `Bearer ${getAccessToken()}` },
        reconnectDelay: 0,
        onConnect: () => {
          setStatus('connected');
          setError('');
          c.subscribe(`/topic/groups/${groupId}/chat`, (frame) => merge([JSON.parse(frame.body)]));
          c.subscribe('/user/queue/errors', (frame) => setError(JSON.parse(frame.body).message));
          loadLatest(false); // подтягиваем то, что пришло, пока не было связи
        },
        onStompError: (frame) => setError(frame.headers.message || 'Ошибка соединения'),
        onWebSocketClose: () => {
          if (stopped || client !== c) return;
          setStatus('offline');
          timer = setTimeout(connect, 3000);
        },
      });
      client = c;
      clientRef.current = c;
      c.activate();
    }

    // Мобильные браузеры «замораживают» соединение в фоне — при возврате в приложение переподключаемся сразу
    function onVisible() {
      if (document.visibilityState === 'visible' && !(client && client.connected)) {
        connect();
      }
    }

    loadLatest(true);
    connect();
    document.addEventListener('visibilitychange', onVisible);
    return () => {
      stopped = true;
      clearTimeout(timer);
      document.removeEventListener('visibilitychange', onVisible);
      const c = client;
      client = null;
      clientRef.current = null;
      if (c) c.deactivate();
    };
  }, [groupId, loadLatest, merge]);

  // Прокрутка: к новым сообщениям (если читаем «внизу») или сохранение позиции при подгрузке истории
  useLayoutEffect(() => {
    const el = listRef.current;
    if (!el) return;
    if (scrollFix.current !== null) {
      el.scrollTop = el.scrollHeight - scrollFix.current;
      scrollFix.current = null;
    } else if (stickToBottom.current) {
      el.scrollTop = el.scrollHeight;
    }
  }, [messages]);

  // Отметка «прочитано» для самого свежего сообщения
  useEffect(() => {
    if (messages.length === 0) return undefined;
    const lastId = messages[messages.length - 1].id;
    if (lastId <= lastReadRef.current || document.visibilityState !== 'visible') return undefined;
    const t = setTimeout(() => {
      lastReadRef.current = lastId;
      request(`/api/groups/${groupId}/chat/read`, { method: 'POST', body: { lastMessageId: lastId } })
        .then(() => onRead && onRead())
        .catch(() => {});
    }, 400);
    return () => clearTimeout(t);
  }, [messages, groupId, onRead]);

  function onScroll() {
    const el = listRef.current;
    if (el) stickToBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < 80;
  }

  function send(e) {
    e.preventDefault();
    const content = text.trim();
    if (!content) return;
    const client = clientRef.current;
    if (!client || !client.connected) {
      setError('Нет соединения с чатом');
      return;
    }
    client.publish({ destination: `/app/groups/${groupId}/chat.send`, body: JSON.stringify({ content }) });
    setText('');
    stickToBottom.current = true;
  }

  return (
    <div className="chat">
      <div className={status === 'connected' ? 'chat-status ok' : 'chat-status'}>{STATUS_LABELS[status]}</div>

      <div className="chat-list" ref={listRef} onScroll={onScroll}>
        {hasMore && (
          <button type="button" className="secondary" onClick={loadOlder}>Загрузить ранние сообщения</button>
        )}
        {messages.length === 0 && <p className="muted center">Сообщений пока нет. Напишите первым!</p>}
        {messages.map((m) => (
          <div key={m.id} className={m.senderId === me.id ? 'msg mine' : 'msg'}>
            {m.senderId !== me.id && <div className="msg-author">{m.senderName}</div>}
            <div className="msg-text">{m.content}</div>
            <div className="msg-time">{fmtTime(m.createdAt)}</div>
          </div>
        ))}
      </div>

      {error && <div className="error">{error}</div>}

      <form className="chat-form" onSubmit={send}>
        <input value={text} onChange={(e) => setText(e.target.value)} maxLength={4000} placeholder="Сообщение" />
        <button type="submit">Отправить</button>
      </form>
    </div>
  );
}
