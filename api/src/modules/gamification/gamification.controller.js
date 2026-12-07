const gamificationService = require('./gamification.service');

exports.getProfile = async (req, res) => {
  const profile = await gamificationService.getProfile(req.user.id);
  res.json(profile);
};

exports.getHistory = async (req, res) => {
  const history = await gamificationService.getHistory(req.user.id, {
    page: req.query.page,
    limit: req.query.limit,
    category: req.query.category
  });
  res.json(history);
};

exports.getAchievements = async (req, res) => {
  const data = await gamificationService.getAchievements(req.user.id);
  res.json(data);
};

exports.getQuests = async (req, res) => {
  const data = await gamificationService.getQuests(req.user.id);
  res.json(data);
};

exports.getStreaks = async (req, res) => {
  const data = await gamificationService.getStreaks(req.user.id);
  res.json(data);
};

exports.getUnlocks = async (req, res) => {
  const data = await gamificationService.getUnlocks(req.user.id);
  res.json(data);
};
