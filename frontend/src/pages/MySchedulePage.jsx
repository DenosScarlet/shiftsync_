import { useCallback, useEffect, useState } from 'react';
import { errorText, request } from '../api.js';
import EntryForm from '../components/EntryForm.jsx';
import WeekNav from '../components/WeekNav.jsx';
import { buildPayload, emptyForm, formFromEntry } from '../entryForm.js';
import { addDays, fmtDayTitle, fmtTime, groupByDay, startOfWeek } from '../time.js';

export default function MySchedulePage() {
  const [weekStart, setWeekStart] = useState(() => startOfWeek());
  const [items, setItems] = useState(null);
  const [types, setTypes] = useState([]);
  const [groups, setGroups] = useState([]);
  const [editor, setEditor] = useState(null); // { id, form } — id = null при создании
  const [error, setError] = useState('');
  const [saveError, setSaveError] = useState('');

  const reload = useCallback(async () => {
    try {
      setError('');
      const from = encodeURIComponent(weekStart.toISOString());
      const to = encodeURIComponent(addDays(weekStart, 7).toISOString());
      setItems(await request(`/api/schedule/entries?from=${from}&to=${to}`));
    } catch (e) {
      setError(errorText(e));
    }
  }, [weekStart]);

  useEffect(() => {
    setItems(null);
    reload();
  }, [reload]);

  useEffect(() => {
    request('/api/schedule/entry-types').then(setTypes).catch(() => {});
    request('/api/groups').then(setGroups).catch(() => {});
  }, []);

  function startCreate() {
    setSaveError('');
    setEditor({ id: null, form: emptyForm() });
  }

  async function startEdit(occurrence) {
    setSaveError('');
    try {
      const entry = await request(`/api/schedule/entries/${occurrence.entryId}`);
      setEditor({ id: entry.id, form: formFromEntry(entry) });
    } catch (e) {
      setError(errorText(e));
    }
  }

  async function save(form) {
    const { payload, error: validation } = buildPayload(form);
    if (validation) {
      setSaveError(validation);
      return;
    }
    try {
      if (editor.id === null) {
        await request('/api/schedule/entries', { method: 'POST', body: payload });
      } else {
        await request(`/api/schedule/entries/${editor.id}`, { method: 'PUT', body: payload });
      }
      setEditor(null);
      await reload();
    } catch (e) {
      setSaveError(e.status === 409 ? 'Запись уже изменена в другом месте. Закройте форму и откройте запись заново.' : errorText(e));
    }
  }

  async function remove(occurrence) {
    const what = occurrence.recurring ? 'всю серию повторяющихся записей' : 'запись';
    if (!window.confirm(`Удалить ${what}?`)) return;
    try {
      await request(`/api/schedule/entries/${occurrence.entryId}`, { method: 'DELETE' });
      await reload();
    } catch (e) {
      setError(errorText(e));
    }
  }

  const days = items ? groupByDay(items, (o) => o.startsAt) : [];

  return (
    <div>
      <div className="row between">
        <h2>Моё расписание</h2>
        {!editor && <button type="button" onClick={startCreate}>+ Добавить</button>}
      </div>

      {editor && (
        <EntryForm
          key={editor.id ?? 'new'}
          initial={editor.form}
          types={types}
          groups={groups}
          submitLabel={editor.id === null ? 'Добавить' : 'Сохранить'}
          error={saveError}
          onSubmit={save}
          onCancel={() => setEditor(null)}
        />
      )}

      <WeekNav weekStart={weekStart} onChange={setWeekStart} />
      {error && <div className="error">{error}</div>}
      {items === null && !error && <p className="muted">Загрузка…</p>}
      {items && days.length === 0 && <p className="muted">На этой неделе записей нет.</p>}

      {days.map((day) => (
        <section key={day.date.toISOString()} className="day">
          <h3>{fmtDayTitle(day.date)}</h3>
          <ul className="list">
            {day.items.map((o, i) => (
              <li key={`${o.entryId}-${o.startsAt}-${i}`} className={o.busy ? 'card occ own' : 'card occ own free'}>
                <div className="occ-time">{fmtTime(o.startsAt)} – {fmtTime(o.endsAt)}</div>
                <div>
                  {o.title || 'Без названия'}
                  {!o.busy && <span className="muted"> (свободен)</span>}
                  {o.recurring && <span className="muted"> ↻ серия</span>}
                </div>
                <div className="row">
                  <button type="button" className="secondary small" onClick={() => startEdit(o)}>
                    {o.recurring ? 'Изменить серию' : 'Изменить'}
                  </button>
                  <button type="button" className="danger small" onClick={() => remove(o)}>Удалить</button>
                </div>
              </li>
            ))}
          </ul>
        </section>
      ))}
    </div>
  );
}
