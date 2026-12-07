const Streak = require('./streak.model');
const config = require('./gamificationConfig');

exports.formatStreak = (s) => ({
  key: s.key,
  activity: s.key,
  current: s.current || 0,
  currentStreak: s.current || 0,
  longest: s.longest || 0,
  longestStreak: s.longest || 0,
  lastDate: s.lastDate || null,
  lastLoggedDate: s.lastDate || null,
  history: s.history || []
});

exports.nextStreak = (prev, eventDateStr) => {
  if (!eventDateStr) {
    return prev || { current: 0, longest: 0, lastDate: null, history: [] };
  }
  const existingHistory = Array.isArray(prev?.history) ? [...prev.history] : [];

  if (!prev || !prev.lastDate) {
    return {
      current: 1,
      longest: 1,
      lastDate: eventDateStr,
      history: [{ date: eventDateStr, count: 1 }]
    };
  }

  const last = new Date(`${prev.lastDate}T00:00:00Z`);
  const current = new Date(`${eventDateStr}T00:00:00Z`);
  const diffDays = Math.round((current - last) / (1000 * 60 * 60 * 24));

  const idx = existingHistory.findIndex((h) => h.date === eventDateStr);
  if (idx >= 0) {
    existingHistory[idx] = { date: eventDateStr, count: (existingHistory[idx].count || 0) + 1 };
  } else {
    existingHistory.push({ date: eventDateStr, count: 1 });
  }
  const trimmedHistory = existingHistory
    .sort((a, b) => a.date.localeCompare(b.date))
    .slice(-60);

  if (diffDays <= 0) {
    return {
      current: prev.current,
      longest: prev.longest,
      lastDate: prev.lastDate,
      history: trimmedHistory
    };
  }
  if (diffDays === 1) {
    const newCurrent = prev.current + 1;
    return {
      current: newCurrent,
      longest: Math.max(newCurrent, prev.longest),
      lastDate: eventDateStr,
      history: trimmedHistory
    };
  }
  return {
    current: 1,
    longest: prev.longest,
    lastDate: eventDateStr,
    history: trimmedHistory
  };
};

exports.recordEvent = async (userId, key, eventDateStr, dbSession = null) => {
  const streakDef = config.streaks.find((s) => s.key === key);
  if (streakDef && streakDef.category === 'wellbeing') {
    return null;
  }

  const findQuery = Streak.findOne({ userId, key });
  if (dbSession && typeof findQuery.session === 'function') findQuery.session(dbSession);
  const streak = await findQuery;

  const prev = streak
    ? { current: streak.current, longest: streak.longest, lastDate: streak.lastDate, history: streak.history }
    : null;
  const next = exports.nextStreak(prev, eventDateStr);

  if (!streak) {
    if (dbSession) {
      const [created] = await Streak.create([{ userId, key, ...next }], { session: dbSession });
      return created;
    }
    return Streak.create({ userId, key, ...next });
  }

  streak.current = next.current;
  streak.longest = next.longest;
  streak.lastDate = next.lastDate;
  streak.history = next.history;
  await streak.save(dbSession ? { session: dbSession } : undefined);
  return streak;
};
