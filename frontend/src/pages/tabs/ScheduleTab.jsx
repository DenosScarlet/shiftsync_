import { useEffect, useState } from 'react';
import { errorText, request } from '../../api.js';
import WeekNav from '../../components/WeekNav.jsx';
import { addDays, fmtDayTitle, fmtTime, groupByDay, startOfWeek } from '../../time.js';

/** Цвет метки участника: один и тот же человек всегда одного цвета. */
function userColor(userId) {
  return `hsl(${(Number(userId) * 67) % 360} 65% 45%)`;
}

/** Расписание всех участников группы по дням выбранной недели. */
export default function ScheduleTab({ groupId }) {
  const [weekStart, setWeekStart] = useState(() => startOfWeek());
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    setItems(null);
    setError('');
    const from = encodeURIComponent(weekStart.toISOString());
    const to = encodeURIComponent(addDays(weekStart, 7).toISOString());
    request(`/api/groups/${groupId}/schedule?from=${from}&to=${to}`)
      .then((data) => !cancelled && setItems(data))
      .catch((e) => !cancelled && setError(errorText(e)));
    return () => {
      cancelled = true;
    };
  }, [groupId, weekStart]);

  const days = items ? groupByDay(items, (o) => o.startsAt) : [];

  return (
    <div>
      <WeekNav weekStart={weekStart} onChange={setWeekStart} />
      {error && <div className="error">{error}</div>}
      {items === null && !error && <p className="muted">Загрузка…</p>}
      {items && days.length === 0 && <p className="muted">На этой неделе записей нет.</p>}

      {days.map((day) => (
        <section key={day.date.toISOString()} className="day">
          <h3>{fmtDayTitle(day.date)}</h3>
          <ul className="list">
            {day.items.map((o, i) => (
              <li
                key={`${o.entryId}-${o.startsAt}-${i}`}
                className={o.busy ? 'card occ' : 'card occ free'}
                style={{ borderLeftColor: userColor(o.userId) }}
              >
                <div className="occ-time">{fmtTime(o.startsAt)} – {fmtTime(o.endsAt)}</div>
                <div>
                  <strong>{o.displayName}</strong>
                  {o.title ? `: ${o.title}` : ''}
                  {!o.busy && <span className="muted"> (свободен)</span>}
                  {o.recurring && <span className="muted"> ↻</span>}
                </div>
              </li>
            ))}
          </ul>
        </section>
      ))}
    </div>
  );
}
