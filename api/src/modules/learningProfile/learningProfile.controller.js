const lpService = require('./learningProfile.service');

exports.getQuestions = (req, res) => {
  res.json({ questions: lpService.getQuestions() });
};

exports.getProfile = async (req, res) => {
  const profile = await lpService.getProfile(req.user.id);
  res.json(profile);
};

exports.updateProfile = async (req, res) => {
  const profile = await lpService.updateProfile(req.user.id, req.body);
  res.json(profile);
};
