export const SITTING_MINUTES = 90;
export const ADVANCE_DAYS = 60;
export const TIMES = Array.from({ length: 19 }, (_, i) => String(12 + Math.floor(i / 2)).padStart(2,'0') + (i % 2 ? ':30' : ':00'));
export const minutes = time => Number(time.slice(0,2)) * 60 + Number(time.slice(3));
export const clock = minute => String(Math.floor(minute / 60)).padStart(2,'0') + ':' + String(minute % 60).padStart(2,'0');
export function localNow(now = Date.now()) {
  // The fictional dining room uses Aktau time (UTC+5) year-round.
  const local = new Date(now + 5 * 3600000).toISOString();
  return { date: local.slice(0,10), minute: minutes(local.slice(11,16)) };
}
export function addDays(date, days) {
  const dt = new Date(date + 'T12:00:00Z');
  dt.setUTCDate(dt.getUTCDate() + days);
  return dt.toISOString().slice(0,10);
}
export function serviceSlotValid(date, time, now = Date.now()) {
  if (typeof date !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(date) || !TIMES.includes(time) || Number.isNaN(Date.parse(date + 'T12:00:00Z'))) return false;
  const local = localNow(now);
  return addDays(date, 0) === date && date >= local.date && date <= addDays(local.date, ADVANCE_DAYS) &&
    (date > local.date || minutes(time) >= Math.floor(local.minute / 30) * 30);
}
export function defaultSlot(immediate = false, now = Date.now()) {
  const local = localNow(now);
  const next = immediate ? Math.floor(local.minute / 30) * 30 : Math.ceil(local.minute / 30) * 30;
  const threshold = Math.max(immediate ? 720 : 1140, next);
  const time = TIMES.find(t => minutes(t) >= threshold);
  return time ? { date: local.date, time } : { date: addDays(local.date,1), time: immediate ? '12:00' : '19:00' };
}
export const formatDate = (date, short = false) => new Intl.DateTimeFormat('en-GB', { weekday: short ? undefined : 'short', day: 'numeric', month: short ? 'short' : 'long', timeZone: 'UTC' }).format(new Date(date + 'T12:00:00Z'));
