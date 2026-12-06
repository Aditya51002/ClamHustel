const MoodEntry = require('./mood.model');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');

exports.createMood = async (userId, data) => {
  const entry = await MoodEntry.create({ ...data, userId });
  eventBus.emit(eventTypes.MOOD_LOGGED, { userId, moodId: entry._id, score: entry.score });
  return entry;
};

exports.getMoods = async (userId, from, to) => {
  const query = { userId };
  if (from || to) {
    query.loggedAt = {};
    if (from) query.loggedAt.$gte = new Date(from);
    if (to) query.loggedAt.$lte = new Date(to);
  }
  return await MoodEntry.find(query).sort({ loggedAt: -1 });
};

exports.calculateSummary = (moods) => {
  if (!moods.length) return { avg: 0, trend: 0, topTags: [] };
  
  const sum = moods.reduce((acc, m) => acc + m.score, 0);
  const avg = sum / moods.length;
  
  // simple trend: compare first half (older) with second half (newer) if sorted desc
  // Wait, if they are sorted desc, first half is newer.
  let trend = 0;
  if (moods.length >= 2) {
    const half = Math.floor(moods.length / 2);
    const newer = moods.slice(0, half);
    const older = moods.slice(half);
    const newerAvg = newer.reduce((acc, m) => acc + m.score, 0) / newer.length;
    const olderAvg = older.reduce((acc, m) => acc + m.score, 0) / older.length;
    trend = newerAvg - olderAvg;
  }
  
  const tagCounts = {};
  moods.forEach(m => {
    (m.tags || []).forEach(tag => {
      tagCounts[tag] = (tagCounts[tag] || 0) + 1;
    });
  });
  
  const topTags = Object.entries(tagCounts)
    .sort((a, b) => b[1] - a[1])
    .slice(0, 3)
    .map(e => e[0]);
    
  return { avg, trend, topTags };
};

exports.getSummary = async (userId, days) => {
  const from = new Date();
  from.setDate(from.getDate() - days);
  
  const moods = await MoodEntry.find({ userId, loggedAt: { $gte: from } }).sort({ loggedAt: -1 });
  return exports.calculateSummary(moods);
};
