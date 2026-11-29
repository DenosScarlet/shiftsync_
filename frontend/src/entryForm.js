import { fromLocalInputValue, pad, toLocalInputValue } from './time.js';

export const WEEKDAYS = [
  ['MONDAY', 'Пн'], ['TUESDAY', 'Вт'], ['WEDNESDAY', 'Ср'], ['THURSDAY', 'Чт'],
  ['FRIDAY', 'Пт'], ['SATURDAY', 'Сб'], ['SUNDAY', 'Вс'],
];

export const REPEAT_OPTIONS = [
  ['NONE', 'Не повторять'], ['DAILY', 'Каждый день'], ['WEEKLY', 'Каждую неделю'], ['MONTHLY', 'Каждый месяц'],
];

function localValue(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
    + `T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

/** Пустая форма: начало — ближайший полный час, длительность 1 час. */
export function emptyForm(now = new Date()) {
  const start = new Date(now);
  start.setMinutes(0, 0, 0);
  start.setHours(start.getHours() + 1);
  const end = new Date(start);
  end.setHours(end.getHours() + 1);
  return {
    title: '', entryTypeId: '', start: localValue(start), end: localValue(end), busy: true, groupId: '',
    repeat: 'NONE', interval: 1, byDay: [], endMode: 'NEVER', untilDate: '', count: 10, version: null,
  };
}

/** Ответ сервера (ScheduleEntryResponse) -> значения формы. */
export function formFromEntry(entry) {
  const r = entry.recurrence;
  return {
    title: entry.title || '',
    entryTypeId: entry.entryTypeId == null ? '' : String(entry.entryTypeId),
    start: toLocalInputValue(entry.startsAt),
    end: toLocalInputValue(entry.endsAt),
    busy: entry.busy,
    groupId: entry.groupId == null ? '' : String(entry.groupId),
    repeat: r ? r.frequency : 'NONE',
    interval: r ? r.interval : 1,
    byDay: r && r.byDay ? [...r.byDay] : [],
    endMode: r && r.untilDate ? 'UNTIL' : r && r.occurrences ? 'COUNT' : 'NEVER',
    untilDate: r && r.untilDate ? r.untilDate : '',
    count: r && r.occurrences ? r.occurrences : 10,
    version: entry.version,
  };
}

/** Значения формы -> тело запроса к API. Возвращает { payload } или { error }. */
export function buildPayload(form) {
  if (!form.start || !form.end) return { error: 'Укажите начало и конец' };
  if (new Date(form.end) <= new Date(form.start)) return { error: 'Конец должен быть позже начала' };

  let recurrence = null;
  if (form.repeat !== 'NONE') {
    const interval = Number(form.interval);
    if (!Number.isInteger(interval) || interval < 1) return { error: 'Шаг повторения — целое число от 1' };
    if (form.endMode === 'UNTIL' && !form.untilDate) return { error: 'Укажите дату окончания повторов' };
    const count = Number(form.count);
    if (form.endMode === 'COUNT' && (!Number.isInteger(count) || count < 1)) {
      return { error: 'Число повторов — целое число от 1' };
    }
    recurrence = {
      frequency: form.repeat,
      interval,
      byDay: form.repeat === 'WEEKLY' && form.byDay.length > 0 ? form.byDay : null,
      untilDate: form.endMode === 'UNTIL' ? form.untilDate : null,
      occurrences: form.endMode === 'COUNT' ? count : null,
    };
  }

  return {
    payload: {
      title: form.title.trim() || null,
      startsAt: fromLocalInputValue(form.start),
      endsAt: fromLocalInputValue(form.end),
      busy: form.busy,
      entryTypeId: form.entryTypeId === '' ? null : Number(form.entryTypeId),
      groupId: form.groupId === '' ? null : Number(form.groupId),
      recurrence,
      version: form.version,
    },
  };
}
