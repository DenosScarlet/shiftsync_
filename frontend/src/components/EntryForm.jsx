import { useState } from 'react';
import { REPEAT_OPTIONS, WEEKDAYS } from '../entryForm.js';

/** Форма создания/изменения записи расписания. */
export default function EntryForm({ initial, types, groups, submitLabel, error, onSubmit, onCancel }) {
  const [form, setForm] = useState(initial);
  const set = (field) => (e) => {
    const value = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
    setForm((f) => ({ ...f, [field]: value }));
  };
  const toggleDay = (day) =>
    setForm((f) => ({
      ...f,
      byDay: f.byDay.includes(day) ? f.byDay.filter((d) => d !== day) : [...f.byDay, day],
    }));

  return (
    <form
      className="card form"
      onSubmit={(e) => {
        e.preventDefault();
        onSubmit(form);
      }}
    >
      <label>
        Название
        <input value={form.title} onChange={set('title')} maxLength={200} placeholder="Например, работа" />
      </label>

      <div className="grid2">
        <label>
          Начало
          <input type="datetime-local" value={form.start} onChange={set('start')} required />
        </label>
        <label>
          Конец
          <input type="datetime-local" value={form.end} onChange={set('end')} required />
        </label>
      </div>

      <div className="grid2">
        <label>
          Тип
          <select value={form.entryTypeId} onChange={set('entryTypeId')}>
            <option value="">Не указан</option>
            {types.map((t) => (
              <option key={t.id} value={t.id}>{t.name}</option>
            ))}
          </select>
        </label>
        <label>
          Видна в группе
          <select value={form.groupId} onChange={set('groupId')}>
            <option value="">Во всех моих группах</option>
            {groups.map((g) => (
              <option key={g.id} value={g.id}>{g.name}</option>
            ))}
          </select>
        </label>
      </div>

      <label className="check">
        <input type="checkbox" checked={form.busy} onChange={set('busy')} />
        Занят в это время
      </label>

      <label>
        Повторение
        <select value={form.repeat} onChange={set('repeat')}>
          {REPEAT_OPTIONS.map(([value, label]) => (
            <option key={value} value={value}>{label}</option>
          ))}
        </select>
      </label>

      {form.repeat !== 'NONE' && (
        <>
          <label>
            Повторять каждые (шаг)
            <input type="number" min="1" max="365" value={form.interval} onChange={set('interval')} />
          </label>

          {form.repeat === 'WEEKLY' && (
            <div>
              <div className="field-label">Дни недели (если не выбрать — день начала)</div>
              <div className="chips">
                {WEEKDAYS.map(([value, label]) => (
                  <button
                    type="button"
                    key={value}
                    className={form.byDay.includes(value) ? 'chip on' : 'chip'}
                    onClick={() => toggleDay(value)}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>
          )}

          <label>
            Закончить
            <select value={form.endMode} onChange={set('endMode')}>
              <option value="NEVER">Никогда</option>
              <option value="UNTIL">В указанную дату</option>
              <option value="COUNT">После N повторов</option>
            </select>
          </label>
          {form.endMode === 'UNTIL' && (
            <label>
              Последняя дата
              <input type="date" value={form.untilDate} onChange={set('untilDate')} />
            </label>
          )}
          {form.endMode === 'COUNT' && (
            <label>
              Всего вхождений (с первым)
              <input type="number" min="1" max="1000" value={form.count} onChange={set('count')} />
            </label>
          )}
        </>
      )}

      {error && <div className="error">{error}</div>}

      <div className="row">
        <button type="submit">{submitLabel}</button>
        <button type="button" className="secondary" onClick={onCancel}>Отмена</button>
      </div>
    </form>
  );
}
