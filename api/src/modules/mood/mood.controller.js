const moodService = require('./mood.service');

exports.createMood = async (req, res) => {
  const result = await moodService.createMood(req.user.id, req.body);
  res.status(201).json(result);
};

exports.getMoods = async (req, res) => {
  const { from, to } = req.query;
  const moods = await moodService.getMoods(req.user.id, from, to);
  res.json({ moods });
};

exports.getSummary = async (req, res) => {
  const { days } = req.query;
  const summary = await moodService.getSummary(req.user.id, days);
  res.json(summary);
};
