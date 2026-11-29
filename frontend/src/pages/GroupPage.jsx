import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { errorText, request } from '../api.js';
import { useAuth } from '../auth.jsx';
import ChatTab from './tabs/ChatTab.jsx';
import FreeTimeTab from './tabs/FreeTimeTab.jsx';
import MembersTab from './tabs/MembersTab.jsx';
import ScheduleTab from './tabs/ScheduleTab.jsx';

const TABS = [
  ['schedule', 'Расписание'],
  ['free', 'Свободно'],
  ['chat', 'Чат'],
  ['members', 'Участники'],
];

export default function GroupPage() {
  const { groupId } = useParams();
  const { user } = useAuth();
  const [group, setGroup] = useState(null);
  const [error, setError] = useState('');
  const [tab, setTab] = useState('schedule');
  const [unread, setUnread] = useState(0);

  useEffect(() => {
    let cancelled = false;
    setGroup(null);
    setError('');
    setTab('schedule');
    (async () => {
      try {
        const details = await request(`/api/groups/${groupId}`);
        if (cancelled) return;
        setGroup(details);
        const u = await request(`/api/groups/${groupId}/chat/unread`);
        if (!cancelled) setUnread(u.count);
      } catch (e) {
        if (!cancelled) setError(errorText(e));
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [groupId]);

  if (error) {
    return (
      <div>
        <div className="error">{error}</div>
        <Link to="/">К моим группам</Link>
      </div>
    );
  }
  if (!group) return <p className="muted">Загрузка…</p>;

  const myRole = group.members.find((m) => m.userId === user.id)?.role;

  return (
    <div>
      <p><Link to="/">‹ Все группы</Link></p>
      <h2>{group.name}</h2>

      <div className="tabs" role="tablist">
        {TABS.map(([key, label]) => (
          <button
            type="button"
            role="tab"
            key={key}
            className={tab === key ? 'tab on' : 'tab'}
            onClick={() => setTab(key)}
          >
            {label}
            {key === 'chat' && unread > 0 && <span className="badge">{unread}</span>}
          </button>
        ))}
      </div>

      {tab === 'schedule' && <ScheduleTab groupId={groupId} />}
      {tab === 'free' && <FreeTimeTab groupId={groupId} />}
      {tab === 'chat' && <ChatTab groupId={groupId} me={user} onRead={() => setUnread(0)} />}
      {tab === 'members' && <MembersTab group={group} myRole={myRole} />}
    </div>
  );
}
