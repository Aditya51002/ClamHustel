const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');
const xpService = require('./xp.service');
const streakService = require('./streak.service');
const challengeService = require('./challenge.service');
const config = require('./gamificationConfig');

const safeExecute = async (fn) => {
  try {
    await fn();
  } catch (err) {
    console.error('Gamification listener error:', err);
  }
};

eventBus.on(eventTypes.TASK_COMPLETED, async (event) => {
  safeExecute(async () => {
    // we need task priority from db if not in event, but let's assume event has priority or fetch task
    const Task = require('../tasks/task.model');
    const task = await Task.findById(event.taskId).lean();
    const priority = task ? task.priority : 'med';
    await xpService.awardXp(event.userId, eventTypes.TASK_COMPLETED, event.taskId.toString(), { priority });
    await challengeService.checkChallenges(event.userId, eventTypes.TASK_COMPLETED, event);
  });
});

eventBus.on(eventTypes.POMODORO_COMPLETED, async (event) => {
  safeExecute(async () => {
    await xpService.awardXp(event.userId, eventTypes.POMODORO_COMPLETED, event.sessionId.toString(), { focusMin: event.focusMin });
  });
});

eventBus.on(eventTypes.FOCUS_COMPLETED, async (event) => {
  safeExecute(async () => {
    await xpService.awardXp(event.userId, eventTypes.FOCUS_COMPLETED, event.sessionId, event);
    const todayStr = new Date().toISOString().split('T')[0];
    for (const s of config.streaks) {
      if (s.trigger === eventTypes.FOCUS_COMPLETED && (!s.requireStrict || event.strict)) {
        await streakService.recordEvent(event.userId, s.key, todayStr);
      }
    }
  });
});

eventBus.on(eventTypes.QUIZ_SUBMITTED, async (event) => {
  safeExecute(async () => {
    await xpService.awardXp(event.userId, eventTypes.QUIZ_SUBMITTED, event.quizId.toString(), event);
  });
});

eventBus.on(eventTypes.DAILY_GOAL_MET, async (event) => {
  safeExecute(async () => {
    await xpService.awardXp(event.userId, eventTypes.DAILY_GOAL_MET, event.date, event);
    const todayStr = event.date;
    for (const s of config.streaks) {
      if (s.trigger === eventTypes.DAILY_GOAL_MET) {
        await streakService.recordEvent(event.userId, s.key, todayStr);
      }
    }
    await challengeService.checkChallenges(event.userId, eventTypes.DAILY_GOAL_MET, event);
  });
});

eventBus.on(eventTypes.MOOD_LOGGED, async (event) => {
  safeExecute(async () => {
    await xpService.awardXp(event.userId, eventTypes.MOOD_LOGGED, event.moodId.toString(), event);
  });
});
