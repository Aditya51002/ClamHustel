const Subject = require('../subjects/subject.model');
const Task = require('../tasks/task.model');
const StudySession = require('./studySession.model');
const StudyPlan = require('./studyPlan.model');
const LearningProfile = require('../learningProfile/learningProfile.model');
const MoodEntry = require('../mood/mood.model');

const HISTORY_DAYS = 14;
const ITEM_LIMIT = 20;

const toIsoDate = (date) => date.toISOString().slice(0, 10);

/**
 * Builds bounded, user-scoped academic and optional mood context for AI study planning.
 * Raw journal content is never included, and cross-user records are never accessed.
 */
exports.buildStudyPlanContext = async (
  userId,
  {
    useLearningProfile = true,
    includeMoodContext = false
  } = {}
) => {
  const now = new Date();
  const todayIso = toIsoDate(now);
  const windowStartDate = new Date(now.getTime() - HISTORY_DAYS * 24 * 60 * 60 * 1000);
  const windowStartIso = toIsoDate(windowStartDate);
  const moodWindowStart = new Date(now.getTime() - 7 * 24 * 60 * 60 * 1000);

  const [
    subjects,
    recentCompletedTasks,
    openTasks,
    recentSessions,
    activePlans,
    learningProfile,
    recentMoods
  ] = await Promise.all([
    Subject.find({ userId }).sort({ updatedAt: -1 }).limit(ITEM_LIMIT).lean(),
    Task.find({ userId, status: 'done' })
      .sort({ completedAt: -1, updatedAt: -1 })
      .limit(10)
      .lean(),
    Task.find({ userId, status: { $ne: 'done' } })
      .sort({ dueAt: 1 })
      .limit(ITEM_LIMIT)
      .lean(),
    StudySession.find({ userId, date: { $gte: windowStartIso } })
      .sort({ date: -1, startMin: -1 })
      .limit(ITEM_LIMIT)
      .lean(),
    StudyPlan.find({ userId, status: { $in: ['ACCEPTED', 'ACTIVE'] } })
      .sort({ updatedAt: -1 })
      .limit(5)
      .lean(),
    useLearningProfile
      ? LearningProfile.findOne({ userId }).lean()
      : Promise.resolve(null),
    includeMoodContext
      ? MoodEntry.find({ userId, loggedAt: { $gte: moodWindowStart } })
        .sort({ loggedAt: -1 })
        .limit(14)
        .lean()
      : Promise.resolve(null)
  ]);

  const subjectNames = new Map(subjects.map((s) => [s._id.toString(), s.name]));
  const missedTasks = openTasks.filter((t) => t.dueAt && new Date(t.dueAt) < now);
  const completedSessionCount = recentSessions.filter((s) => s.done).length;

  const learningPreferences = learningProfile
    ? {
        peakFocusPeriod: learningProfile.peakFocusPeriod || null,
        preferredSessionMin: learningProfile.preferredSessionMin || null,
        preferredBreakMin: learningProfile.preferredBreakMin || null,
        weeklyStudyHoursTarget: learningProfile.weeklyStudyHoursTarget || null
      }
    : null;

  let wellnessSummary = { included: false };
  if (includeMoodContext && Array.isArray(recentMoods)) {
    const scores = recentMoods.map((m) => m.score).filter(Number.isFinite);
    const avgScore = scores.length
      ? Number((scores.reduce((sum, s) => sum + s, 0) / scores.length).toFixed(1))
      : null;
    const tagCounts = {};
    recentMoods.forEach((m) => {
      (m.tags || []).forEach((tag) => {
        tagCounts[tag] = (tagCounts[tag] || 0) + 1;
      });
    });
    const topTags = Object.entries(tagCounts)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 4)
      .map(([tag]) => tag);

    wellnessSummary = {
      included: true,
      entryCount: recentMoods.length,
      averageMoodScore: avgScore,
      topTags
    };
  }

  return {
    historyWindow: {
      days: HISTORY_DAYS,
      from: windowStartIso,
      through: todayIso
    },
    academic: {
      subjectCount: subjects.length,
      recentCompletedTasks: recentCompletedTasks.map((t) => ({
        title: t.title,
        subjectName: t.subjectId ? subjectNames.get(t.subjectId.toString()) || null : null,
        priority: t.priority
      })),
      missedTaskCount: missedTasks.length,
      missedTasks: missedTasks.slice(0, 6).map((t) => ({
        title: t.title,
        subjectName: t.subjectId ? subjectNames.get(t.subjectId.toString()) || null : null,
        priority: t.priority,
        estimatedMin: t.estimatedMin
      })),
      recentSessionStats: {
        totalLast14Days: recentSessions.length,
        completedLast14Days: completedSessionCount,
        completedMinutesLast14Days: recentSessions
          .filter((s) => s.done)
          .reduce((sum, s) => sum + s.durationMin, 0)
      },
      activePlans: activePlans.map((p) => ({
        title: p.title,
        status: p.status,
        sessionCount: Array.isArray(p.proposedSessions) ? p.proposedSessions.length : 0
      }))
    },
    learningPreferences,
    wellness: wellnessSummary
  };
};
