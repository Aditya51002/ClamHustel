const DailyGoal = require('./dailyGoal.model');
const LearningProfile = require('../learningProfile/learningProfile.model');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');

const getTodayStr = () => new Date().toISOString().split('T')[0];

exports.getTodayGoal = async (userId) => {
  const date = getTodayStr();
  let goal = await DailyGoal.findOne({ userId, date });
  if (!goal) {
    const profile = await LearningProfile.findOne({ userId }).lean();
    const targetMin = profile?.weeklyStudyHoursTarget ? Math.round((profile.weeklyStudyHoursTarget * 60) / 7) : 120;
    goal = await DailyGoal.create({ userId, date, targetMin, achievedMin: 0 });
  }
  return goal;
};

exports.addAchievedMinutes = async (userId, minutes) => {
  const date = getTodayStr();
  let goal = await exports.getTodayGoal(userId);
  
  goal.achievedMin += minutes;
  
  if (goal.achievedMin >= goal.targetMin && !goal.metEmitted) {
    goal.metEmitted = true;
    eventBus.emit(eventTypes.DAILY_GOAL_MET, { userId, date, targetMin: goal.targetMin });
  }
  
  await goal.save();
  return goal;
};

exports.updateTarget = async (userId, targetMin) => {
  const date = getTodayStr();
  let goal = await exports.getTodayGoal(userId);
  goal.targetMin = targetMin;
  if (goal.achievedMin >= goal.targetMin && !goal.metEmitted) {
    goal.metEmitted = true;
    eventBus.emit(eventTypes.DAILY_GOAL_MET, { userId, date, targetMin: goal.targetMin });
  }
  await goal.save();
  return goal;
};
