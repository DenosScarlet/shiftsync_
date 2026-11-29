import { addDays, fmtWeekRange, startOfWeek } from '../time.js';

/** Переключатель недели: ‹ диапазон дат › и кнопка «Сегодня». */
export default function WeekNav({ weekStart, onChange }) {
  return (
    <div className="weeknav">
      <button type="button" onClick={() => onChange(addDays(weekStart, -7))} aria-label="Предыдущая неделя">‹</button>
      <span className="weeknav-label">{fmtWeekRange(weekStart)}</span>
      <button type="button" onClick={() => onChange(addDays(weekStart, 7))} aria-label="Следующая неделя">›</button>
      <button type="button" className="secondary" onClick={() => onChange(startOfWeek())}>Сегодня</button>
    </div>
  );
}
