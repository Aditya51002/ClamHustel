const Streak = require('./streak.model');

exports.nextStreak = (prev, eventDateStr) => {
  if (!prev || !prev.lastDate) {
    return { current: 1, longest: 1, lastDate: eventDateStr };
  }

  const last = new Date(prev.lastDate);
  const current = new Date(eventDateStr);
  
  const diffTime = current - last;
  const diffDays = Math.round(diffTime / (1000 * 60 * 60 * 24));

  if (diffDays === 0) {
    // Same day, unchanged current
    return { current: prev.current, longest: prev.longest, lastDate: prev.lastDate };
  } else if (diffDays === 1) {
    // Next day, increment
    const newCurrent = prev.current + 1;
    return {
      current: newCurrent,
      longest: Math.max(newCurrent, prev.longest),
      lastDate: eventDateStr
    };
  } else {
    // Gap, reset to 1
    return {
      current: 1,
      longest: prev.longest,
      lastDate: eventDateStr
    };
  }
};

exports.recordEvent = async (userId, key, eventDateStr) => {
  let streak = await Streak.findOne({ userId, key });
  const prev = streak ? { current: streak.current, longest: streak.longest, lastDate: streak.lastDate } : null;
  const next = exports.nextStreak(prev, eventDateStr);

  if (!streak) {
    await Streak.create({ userId, key, ...next });
  } else {
    streak.current = next.current;
    streak.longest = next.longest;
    streak.lastDate = next.lastDate;
    await streak.save();
  }
};
