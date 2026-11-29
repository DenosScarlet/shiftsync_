// Вспомогательные функции для дат. Все даты на экране показываются в часовом поясе браузера,
// на сервер уходят в UTC (ISO-строки вида 2026-12-07T07:00:00.000Z).

export function pad(n) {
  return String(n).padStart(2, '0');
}

/** Понедельник недели, в которую попадает дата (00:00 по местному времени). */
export function startOfWeek(date = new Date()) {
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  const shiftFromMonday = (d.getDay() + 6) % 7; // Пн = 0 ... Вс = 6
  d.setDate(d.getDate() - shiftFromMonday);
  return d;
}

export function addDays(date, n) {
  const d = new Date(date);
  d.setDate(d.getDate() + n);
  return d;
}

/** Ключ дня вида 2026-12-07 (по местному времени). */
export function dayKey(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function fmtTime(iso) {
  return new Date(iso).toLocaleTimeString('ru-RU', { hour: '2-digit', minute: '2-digit' });
}

export function fmtDayTitle(date) {
  const s = date.toLocaleDateString('ru-RU', { weekday: 'long', day: 'numeric', month: 'long' });
  return s.charAt(0).toUpperCase() + s.slice(1);
}

export function fmtWeekRange(weekStart) {
  const end = addDays(weekStart, 6);
  const opts = { day: 'numeric', month: 'short' };
  return `${weekStart.toLocaleDateString('ru-RU', opts)} — ${end.toLocaleDateString('ru-RU', opts)}`;
}

export function fmtDuration(minutes) {
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h === 0) return `${m} мин`;
  if (m === 0) return `${h} ч`;
  return `${h} ч ${m} мин`;
}

/** ISO (UTC) -> значение для <input type="datetime-local"> в местном времени. */
export function toLocalInputValue(iso) {
  const d = new Date(iso);
  return `${dayKey(d)}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/** Значение <input type="datetime-local"> (местное время) -> ISO в UTC. */
export function fromLocalInputValue(value) {
  return new Date(value).toISOString();
}

/** Группирует элементы по дню начала; возвращает [{ date, items }] по возрастанию дат. */
export function groupByDay(items, getIso) {
  const map = new Map();
  for (const item of items) {
    const d = new Date(getIso(item));
    const key = dayKey(d);
    if (!map.has(key)) {
      map.set(key, { date: new Date(d.getFullYear(), d.getMonth(), d.getDate()), items: [] });
    }
    map.get(key).items.push(item);
  }
  return [...map.entries()].sort((a, b) => (a[0] < b[0] ? -1 : 1)).map(([, v]) => v);
}
