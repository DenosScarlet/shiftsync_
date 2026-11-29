import { useState } from 'react';
import { errorText, request } from '../../api.js';

const ROLE_LABELS = { OWNER: 'владелец', ADMIN: 'администратор', MEMBER: 'участник' };

export default function MembersTab({ group, myRole }) {
  const [invite, setInvite] = useState(null);
  const [error, setError] = useState('');
  const [copied, setCopied] = useState(false);
  const canInvite = myRole === 'OWNER' || myRole === 'ADMIN';

  async function createInvite() {
    setError('');
    setCopied(false);
    try {
      setInvite(await request(`/api/groups/${group.id}/invitations`, { method: 'POST' }));
    } catch (e) {
      setError(errorText(e));
    }
  }

  const link = invite ? `${window.location.origin}/#/join/${invite.code}` : '';

  async function copy() {
    try {
      await navigator.clipboard.writeText(link);
      setCopied(true);
    } catch {
      setError('Не удалось скопировать — выделите ссылку вручную');
    }
  }

  return (
    <div>
      <ul className="list">
        {group.members.map((m) => (
          <li key={m.userId} className="card row between">
            <span>{m.displayName}</span>
            <span className="muted">{ROLE_LABELS[m.role] || m.role}</span>
          </li>
        ))}
      </ul>

      {canInvite && (
        <div className="card form">
          <h3>Пригласить друга</h3>
          <p className="muted">Ссылка одноразовая и действует 7 дней.</p>
          <button type="button" onClick={createInvite}>Создать приглашение</button>
          {invite && (
            <div>
              <div className="field-label">Код</div>
              <code className="code">{invite.code}</code>
              <div className="field-label">Ссылка</div>
              <code className="code">{link}</code>
              <button type="button" className="secondary" onClick={copy}>
                {copied ? 'Скопировано' : 'Копировать ссылку'}
              </button>
            </div>
          )}
        </div>
      )}
      {error && <div className="error">{error}</div>}
    </div>
  );
}
