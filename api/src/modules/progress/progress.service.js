const XpLedger = require('../gamification/xp.model');
const Streak = require('../gamification/streak.model');
const UserChallenge = require('../gamification/userChallenge.model');
const StudySession = require('../schedules/studySession.model');
const PomodoroSession = require('../pomodoro/pomodoro.model');
const QuizAttempt = require('../quizzes/quizAttempt.model');
const MoodEntry = require('../mood/mood.model');
const xpService = require('../gamification/xp.service');
const config = require('../gamification/gamificationConfig');

exports.getOverview = async (userId) => {
  // 1. Total XP & Level
  const ledgerEntries = await XpLedger.find({ userId }).lean();
  const totalXp = ledgerEntries.reduce((acc, e) => acc + e.amount, 0);
  const levelInfo = xpService.levelFromXp(totalXp, config.levelCurve);

  // 2. Streaks
  const streaks = await Streak.find({ userId }).lean();

  // 3. Active Challenges
  const activeChallenges = await UserChallenge.find({ userId, completedAt: null }).lean();

  // 4. Weekly study minutes per subject
  const oneWeekAgo = new Date();
  oneWeekAgo.setDate(oneWeekAgo.getDate() - 7);
  const oneWeekAgoStr = oneWeekAgo.toISOString().split('T')[0];

  const studyMinutesPipeline = [
    { $match: { userId: require('mongoose').Types.ObjectId.createFromHexString(userId), date: { $gte: oneWeekAgoStr } } },
    { $group: { _id: '$subjectId', totalMin: { $sum: '$durationMin' } } }
  ];
  const weeklyStudyMinutes = await StudySession.aggregate(studyMinutesPipeline);

  // 5. Focus minutes (from Pomodoro)
  const pomodoros = await PomodoroSession.find({ userId, startedAt: { $gte: oneWeekAgo } }).lean();
  const focusMinutes = pomodoros.reduce((acc, p) => acc + p.focusMin, 0);

  // 6. Quiz average score
  const quizAttempts = await QuizAttempt.find({ userId }).lean();
  const quizTotal = quizAttempts.reduce((acc, a) => acc + a.score, 0);
  const quizAverage = quizAttempts.length > 0 ? Math.round(quizTotal / quizAttempts.length) : 0;

  // 7. Mood average
  const moods = await MoodEntry.find({ userId, loggedAt: { $gte: oneWeekAgo } }).lean();
  const moodTotal = moods.reduce((acc, m) => acc + m.score, 0);
  const moodAverage = moods.length > 0 ? Number((moodTotal / moods.length).toFixed(1)) : 0;

  return {
    xp: totalXp,
    level: levelInfo.level,
    xpIntoLevel: levelInfo.xpIntoLevel,
    xpForNext: levelInfo.xpForNext,
    streaks,
    activeChallenges,
    weeklyStudyMinutes,
    focusMinutes,
    quizAverage,
    moodAverage
  };
};
