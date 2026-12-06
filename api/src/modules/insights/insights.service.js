const InsightCache = require('./insightCache.model');
const moodService = require('../mood/mood.service');
const stressService = require('../stress/stress.service');
const journalService = require('../journal/journal.service');
const aiClient = require('../ai/aiClient');

exports.getInsights = async (userId, days) => {
  const date = new Date().toISOString().split('T')[0];
  
  const cached = await InsightCache.findOne({ userId, date, days });
  if (cached) return cached.data;
  
  // 1. Gather Moods
  const from = new Date();
  from.setDate(from.getDate() - days);
  
  const MoodEntry = require('../mood/mood.model');
  const moods = await MoodEntry.find({ userId, loggedAt: { $gte: from } }).sort({ loggedAt: 1 }).lean();
  const moodSeries = moods.map(m => m.score);
  
  // 2. Gather Stress
  const StressAssessment = require('../stress/stress.model');
  const stresses = await StressAssessment.find({ userId, createdAt: { $gte: from } }).sort({ createdAt: 1 }).lean();
  const stressScores = stresses.map(s => s.score);
  
  // 3. Gather Journal Sentiment
  const JournalEntry = require('../journal/journal.model');
  const journals = await JournalEntry.find({ userId, createdAt: { $gte: from }, sentiment: { $ne: null } }).sort({ createdAt: 1 }).lean();
  const journalSentiment = journals.map(j => j.sentiment);
  
  // 4. Study/Focus Stats (mock for now)
  const studyStats = {};
  const focusStats = {};
  
  const payload = {
    moodSeries,
    stressScores,
    journalSentiment,
    studyStats,
    focusStats,
    windowDays: days
  };
  
  const aiResponse = await aiClient.getInsights(payload);
  
  await InsightCache.create({ userId, date, days, data: aiResponse });
  
  return aiResponse;
};
