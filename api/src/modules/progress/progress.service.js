const mongoose = require('mongoose');
const XpLedger = require('../gamification/xp.model');
const Streak = require('../gamification/streak.model');
const UserChallenge = require('../gamification/userChallenge.model');
const StudySession = require('../schedules/studySession.model');
const PomodoroSession = require('../pomodoro/pomodoro.model');
const QuizAttempt = require('../quizzes/quizAttempt.model');
const MoodEntry = require('../mood/mood.model');
const moodService = require('../mood/mood.service');
const focusService = require('../focus/focus.service');
const xpService = require('../gamification/xp.service');
const streakService = require('../gamification/streak.service');
const config = require('../gamification/gamificationConfig');

const toIsoDate = (d) => d.toISOString().slice(0, 10);

exports.getOverview = async (userId, rawDays = 7) => {
  const days = Number(rawDays) === 30 ? 30 : 7;
  const userObjId = mongoose.Types.ObjectId.createFromHexString(String(userId));

  const now = new Date();
  const todayStr = toIsoDate(now);
  const windowStart = new Date(now.getTime() - (days - 1) * 24 * 60 * 60 * 1000);
  const windowStartStr = toIsoDate(windowStart);

  const challengeDefMap = new Map(config.challenges.map((c) => [c.id, c]));

  const [
    xpAgg,
    streaks,
    userChallenges,
    weeklyStudyMinutes,
    dailyStudyAgg,
    sessionSummaryAgg,
    pomodoroAgg,
    focusStats,
    quizSummaryAgg,
    recentQuizDocs,
    moodDocs
  ] = await Promise.all([
    XpLedger.aggregate([
      { $match: { userId: userObjId } },
      {
        $group: {
          _id: '$category',
          total: { $sum: '$amount' }
        }
      }
    ]),
    Streak.find({ userId }).lean(),
    UserChallenge.find({ userId }).sort({ createdAt: -1 }).lean(),
    // Only count completed (done: true) study sessions within [windowStartStr, todayStr]
    StudySession.aggregate([
      {
        $match: {
          userId: userObjId,
          done: true,
          date: { $gte: windowStartStr, $lte: todayStr }
        }
      },
      {
        $group: {
          _id: '$subjectId',
          totalMin: { $sum: '$durationMin' },
          sessionCount: { $sum: 1 }
        }
      }
    ]),
    StudySession.aggregate([
      {
        $match: {
          userId: userObjId,
          done: true,
          date: { $gte: windowStartStr, $lte: todayStr }
        }
      },
      {
        $group: {
          _id: '$date',
          totalMin: { $sum: '$durationMin' },
          sessionCount: { $sum: 1 }
        }
      },
      { $sort: { _id: 1 } }
    ]),
    StudySession.aggregate([
      {
        $match: {
          userId: userObjId,
          date: { $gte: windowStartStr, $lte: todayStr },
          status: { $ne: 'CANCELLED' }
        }
      },
      {
        $group: {
          _id: null,
          scheduledStudySessions: { $sum: 1 },
          completedStudySessions: {
            $sum: { $cond: [{ $eq: ['$done', true] }, 1, 0] }
          }
        }
      }
    ]),
    PomodoroSession.aggregate([
      { $match: { userId: userObjId, startedAt: { $gte: windowStart } } },
      { $group: { _id: null, totalMin: { $sum: '$focusMin' } } }
    ]),
    focusService.getStats(userId, days),
    QuizAttempt.aggregate([
      { $match: { userId: userObjId } },
      {
        $group: {
          _id: null,
          attemptCount: { $sum: 1 },
          averageScore: { $avg: '$score' }
        }
      }
    ]),
    QuizAttempt.find({ userId })
      .sort({ createdAt: -1 })
      .limit(5)
      .select('quizId score durationSec createdAt')
      .lean(),
    MoodEntry.find({ userId, loggedAt: { $gte: windowStart } })
      .sort({ loggedAt: -1 })
      .lean()
  ]);

  let academicXp = 0;
  let wellbeingXp = 0;
  let generalXp = 0;
  for (const row of xpAgg) {
    if (row._id === 'wellbeing') wellbeingXp += row.total || 0;
    else if (row._id === 'academic') academicXp += row.total || 0;
    else generalXp += row.total ?? row.totalXp ?? 0;
  }
  academicXp = Math.max(0, academicXp);
  wellbeingXp = Math.max(0, wellbeingXp);
  const totalXp = Math.max(0, academicXp + wellbeingXp + generalXp);
  const levelInfo = xpService.levelFromXp(totalXp, config.levelCurve);

  const enrichedChallenges = userChallenges
    .filter((uc) => uc.completedAt == null)
    .map((uc) => {
      const def = challengeDefMap.get(uc.challengeId);
      return {
        ...uc,
        title: def?.title || uc.challengeId,
        target: def?.target || null,
        xpReward: def?.xpReward || null,
        window: def?.window || null
      };
    });

  const completedChallengeCount = userChallenges.filter((uc) => uc.completedAt != null).length;

  const dailyStudyMinutes = dailyStudyAgg.map((row) => ({
    date: row._id,
    totalMin: row.totalMin,
    sessionCount: row.sessionCount
  }));

  const completedStudySessions = sessionSummaryAgg[0]?.completedStudySessions || 0;
  const scheduledStudySessions = sessionSummaryAgg[0]?.scheduledStudySessions || 0;
  const totalCompletedStudyMinutes = weeklyStudyMinutes.reduce((sum, r) => sum + (r.totalMin || 0), 0);

  const focusMinutes = focusStats.totalMinutes > 0
    ? focusStats.totalMinutes
    : (pomodoroAgg[0]?.totalMin || 0);

  const quizAttemptCount = quizSummaryAgg[0]?.attemptCount || 0;
  const quizAverage = quizAttemptCount > 0
    ? Math.round(quizSummaryAgg[0].averageScore || 0)
    : 0;

  const moodSummary = moodService.calculateSummary(moodDocs);
  const moodEntryCount = moodDocs.length;
  const moodAverage = moodEntryCount > 0 ? Number(moodSummary.avg.toFixed(1)) : 0;
  const moodTrend = moodEntryCount >= 2 ? Number(moodSummary.trend.toFixed(2)) : null;

  return {
    days,
    xp: totalXp,
    academicXp,
    wellbeingXp,
    level: levelInfo.level,
    xpIntoLevel: levelInfo.xpIntoLevel,
    xpForNext: levelInfo.xpForNext,
    streaks: streaks.map(streakService.formatStreak),
    activeChallenges: enrichedChallenges,
    completedChallengeCount,
    weeklyStudyMinutes,
    dailyStudyMinutes,
    totalCompletedStudyMinutes,
    completedStudySessions,
    scheduledStudySessions,
    focusMinutes,
    focusStats,
    quizAverage,
    quizAttemptCount,
    recentQuizScores: recentQuizDocs.map((a) => ({
      quizId: String(a.quizId),
      score: a.score,
      attemptedAt: a.createdAt ? new Date(a.createdAt).toISOString() : null
    })),
    moodAverage,
    moodEntryCount,
    moodTrend
  };
};
