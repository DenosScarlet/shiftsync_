import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { errorText, request } from '../api.js';

/** Открывается по ссылке-приглашению /#/join/КОД: вступает в группу и переходит в неё. */
export default function JoinPage() {
  const { code } = useParams();
  const navigate = useNavigate();
  const [error, setError] = useState('');
  const started = useRef(false); // в режиме разработки эффект запускается дважды — не вступаем дважды

  useEffect(() => {
    if (started.current) return;
    started.current = true;
    request(`/api/invitations/${encodeURIComponent(code)}/accept`, { method: 'POST' })
      .then((group) => navigate(`/groups/${group.id}`, { replace: true }))
      .catch((e) => setError(errorText(e)));
  }, [code, navigate]);

  if (error) {
    return (
      <div>
        <div className="error">{error}</div>
        <Link to="/">К моим группам</Link>
      </div>
    );
  }
  return <p className="muted">Вступаем в группу…</p>;
}
