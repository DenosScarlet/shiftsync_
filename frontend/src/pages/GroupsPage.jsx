import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { errorText, request } from '../api.js';

export default function GroupsPage() {
  const navigate = useNavigate();
  const [groups, setGroups] = useState(null);
  const [name, setName] = useState('');
  const [code, setCode] = useState('');
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      setGroups(await request('/api/groups'));
    } catch (e) {
      setError(errorText(e));
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  async function createGroup(e) {
    e.preventDefault();
    setError('');
    try {
      const group = await request('/api/groups', { method: 'POST', body: { name } });
      navigate(`/groups/${group.id}`);
    } catch (err) {
      setError(errorText(err));
    }
  }

  async function joinByCode(e) {
    e.preventDefault();
    setError('');
    try {
      const group = await request(`/api/invitations/${encodeURIComponent(code.trim())}/accept`, { method: 'POST' });
      navigate(`/groups/${group.id}`);
    } catch (err) {
      setError(errorText(err));
    }
  }

  return (
    <div>
      <h2>Мои группы</h2>
      {error && <div className="error">{error}</div>}

      {groups === null ? (
        <p className="muted">Загрузка…</p>
      ) : groups.length === 0 ? (
        <p className="muted">Вы пока не состоите ни в одной группе. Создайте свою или вступите по коду приглашения.</p>
      ) : (
        <ul className="list">
          {groups.map((g) => (
            <li key={g.id}>
              <Link to={`/groups/${g.id}`} className="card link-card">{g.name}</Link>
            </li>
          ))}
        </ul>
      )}

      <form className="card form" onSubmit={createGroup}>
        <h3>Создать группу</h3>
        <div className="row">
          <input value={name} onChange={(e) => setName(e.target.value)} maxLength={150} placeholder="Название" required />
          <button type="submit">Создать</button>
        </div>
      </form>

      <form className="card form" onSubmit={joinByCode}>
        <h3>Вступить по коду</h3>
        <div className="row">
          <input value={code} onChange={(e) => setCode(e.target.value)} placeholder="Код приглашения" required />
          <button type="submit">Вступить</button>
        </div>
      </form>
    </div>
  );
}
