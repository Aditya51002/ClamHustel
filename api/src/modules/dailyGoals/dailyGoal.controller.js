const dailyGoalService = require('./dailyGoal.service');

exports.getTodayGoal = async (req, res) => {
  const goal = await dailyGoalService.getTodayGoal(req.user.id);
  res.json(goal);
};

exports.updateTarget = async (req, res) => {
  const goal = await dailyGoalService.updateTarget(req.user.id, req.body.targetMin);
  res.json(goal);
};
