const eventBus = require('./bus');
const eventTypes = require('./types');
require('../modules/gamification/listeners'); // awards XP, streaks and quests
const dailyGoalService = require('../modules/dailyGoals/dailyGoal.service');

eventBus.on(eventTypes.POMODORO_COMPLETED, async ({ userId, focusMin }) => {
  try {
    await dailyGoalService.addAchievedMinutes(userId, focusMin);
  } catch (err) {
    console.error('Error handling POMODORO_COMPLETED event:', err);
  }
});
