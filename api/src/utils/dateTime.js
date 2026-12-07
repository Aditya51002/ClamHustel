const mongoose = require('mongoose');

const toIsoDate = (date) => date.toISOString().slice(0, 10);

function sanitizeTimeZone(timeZone) {
  if (!timeZone || typeof timeZone !== 'string') return 'UTC';
  try {
    Intl.DateTimeFormat('en-US', { timeZone });
    return timeZone;
  } catch {
    return 'UTC';
  }
}

function getTodayInZone(timeZone = 'UTC', now = new Date()) {
  const safeZone = sanitizeTimeZone(timeZone);
  if (safeZone === 'UTC') return toIsoDate(now);
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: safeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).formatToParts(now);
  const map = {};
  for (const part of parts) {
    if (part.type !== 'literal') map[part.type] = part.value;
  }
  return `${map.year}-${map.month}-${map.day}`;
}

function addDaysIso(isoDate, deltaDays) {
  const dt = new Date(`${String(isoDate).slice(0, 10)}T00:00:00Z`);
  dt.setUTCDate(dt.getUTCDate() + deltaDays);
  return toIsoDate(dt);
}

function zonedWallToUtc(isoDate, minuteOfDay = 0, timeZone = 'UTC') {
  const [y, m, d] = String(isoDate).slice(0, 10).split('-').map(Number);
  const hh = Math.floor(minuteOfDay / 60);
  const mm = minuteOfDay % 60;
  const targetUtcGuess = Date.UTC(y, m - 1, d, hh, mm, 0, 0);
  const safeZone = sanitizeTimeZone(timeZone);
  if (safeZone === 'UTC') return new Date(targetUtcGuess);

  const getOffsetMs = (utcMs) => {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone: safeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23'
    }).formatToParts(new Date(utcMs));
    const map = {};
    for (const part of parts) {
      if (part.type !== 'literal') map[part.type] = Number(part.value);
    }
    const asUtc = Date.UTC(map.year, map.month - 1, map.day, map.hour, map.minute, map.second, 0);
    return asUtc - utcMs;
  };

  const offset1 = getOffsetMs(targetUtcGuess);
  const firstPass = targetUtcGuess - offset1;
  const offset2 = getOffsetMs(firstPass);
  return new Date(targetUtcGuess - offset2);
}

function getDayStartUtcInZone(timeZone = 'UTC', now = new Date()) {
  return zonedWallToUtc(getTodayInZone(timeZone, now), 0, timeZone);
}

function getWeekStartInZone(timeZone = 'UTC', now = new Date()) {
  const todayIso = getTodayInZone(timeZone, now);
  const weekday = new Date(`${todayIso}T00:00:00Z`).getUTCDay();
  return addDaysIso(todayIso, -weekday);
}

function supportsTransactions() {
  try {
    const topologyType = mongoose.connection?.client?.topology?.description?.type;
    return topologyType === 'ReplicaSetWithPrimary' || topologyType === 'Sharded';
  } catch {
    return false;
  }
}

module.exports = {
  toIsoDate,
  sanitizeTimeZone,
  getTodayInZone,
  addDaysIso,
  zonedWallToUtc,
  getDayStartUtcInZone,
  getWeekStartInZone,
  supportsTransactions
};
