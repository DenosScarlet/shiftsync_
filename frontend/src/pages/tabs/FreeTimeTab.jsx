import { useEffect, useState } from 'react';
import { errorText, request } from '../../api.js';
import WeekNav from '../../components/WeekNav.jsx';
import { addDays, fmtDayTitle, fmtDuration, fmtTime, groupByDay, startOfWeek } from '../../time.js';

const MIN_OPTIONS = [30, 60, 90, 120, 180, 240];

/** Общее свободное время группы: промежутки, когда не занят ни один участник. */
export default function FreeTimeTab({ groupId }) {
  const [weekStart, setWeekStart] = useState(() => startOfWeek());
  const [minMinutes, setMinMinutes] = useState(60);
  const [dayStartHour, setDayStartHour] = useState(8);
  const [dayEndHour, setDayEndHour] = useState(22);
  const [slots, setSlots] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    setSlots(null);
    setError('');
    if (Number(dayStartHour) >= Number(dayEndHour)) {
      setError('Начало дня должно быть раньше конца');
      return undefined;
    }
    const q = new URLSearchParams({
      from: weekStart.toISOString(),
      to: addDays(weekStart, 7).toISOString(),
      minMinutes: String(minMinutes),
      dayStartHour: String(dayStartHour),
      dayEndHour: String(dayEndHour),
    });
    request(`/api/groups/${groupId}/free-slots?${q}`)
      .then((data) => !cancelled && setSlots(data))
      .catch((e) => !cancelled && setError(errorText(e)));
    return () => {
      cancelled = true;
    };
  }, [groupId, weekStart, minMinutes, dayStartHour, dayEndHour]);

  const days = slots ? groupByDay(slots, (s) => s.startsAt) : [];

  return (
    <div>
      <WeekNav weekStart={weekStart} onChange={setWeekStart} />

      <div className="card form">
        <div className="grid3">
          <label>
            Не короче
            <select value={minMinutes} onChange={(e) => setMinMinutes(Number(e.target.value))}>
              {MIN_OPTIONS.map((m) => (
                <option key={m} value={m}>{fmtDuration(m)}</option>
              ))}
            </select>
          </label>
          <label>
            С часа
            <input type="number" min="0" max="23" value={dayStartHour} onChange={(e) => setDayStartHour(Number(e.target.value))} />
          </label>
          <label>
            До часа
            <input type="number" min="1" max="24" value={dayEndHour} onChange={(e) => setDayEndHour(Number(e.target.value))} />
          </label>
        </div>
      </div>

      {error && <div className="error">{error}</div>}
      {slots === null && !error && <p className="muted">Считаем…</p>}
      {slots && days.length === 0 && <p className="muted">Общего свободного времени на этой неделе нет.</p>}

      {days.map((day) => (
        <section key={day.date.toISOString()} className="day">
          <h3>{fmtDayTitle(day.date)}</h3>
          <ul className="list">
            {day.items.map((s) => (
              <li key={s.startsAt} className="card slot">
                <strong>{fmtTime(s.startsAt)} – {fmtTime(s.endsAt)}</strong>
                <span className="muted">{fmtDuration(s.minutes)}</span>
              </li>
            ))}
          </ul>
        </section>
      ))}
    </div>
  );
}
