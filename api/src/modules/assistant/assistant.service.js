const ChatMessage = require('./chatMessage.model');
const LearningProfile = require('../learningProfile/learningProfile.model');
const MoodEntry = require('../mood/mood.model');
const aiClient = require('../ai/aiClient');
const config = require('../../config');

exports.chat = async (userId, message) => {
  // Save user message
  await ChatMessage.create({ userId, role: 'user', content: message });
  
  // Load history
  const historyRaw = await ChatMessage.find({ userId })
    .sort({ createdAt: -1 })
    .limit(config.CHAT_HISTORY_LIMIT)
    .lean();
    
  // Reverse to get chronological
  const history = historyRaw.reverse().map(m => ({ role: m.role, content: m.content }));
  
  // Load profile + mood context
  const profile = await LearningProfile.findOne({ userId }).lean();
  const latestMood = await MoodEntry.findOne({ userId }).sort({ loggedAt: -1 }).lean();
  
  let profileString = '';
  if (profile) {
    profileString += `Peak focus: ${profile.peakFocusPeriod}. Target hours: ${profile.weeklyStudyHoursTarget}. `;
  }
  if (latestMood) {
    profileString += `Latest mood score: ${latestMood.score}/5.`;
  }

  // Call AI
  const aiResponse = await aiClient.chat(message, history, profileString);
  
  // Store AI reply
  if (aiResponse.reply) {
    await ChatMessage.create({ userId, role: 'model', content: aiResponse.reply });
  }
  
  return aiResponse;
};
