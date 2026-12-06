const focusService = require('./focus.service');

exports.start = async (req, res) => {
  const session = await focusService.startSession(req.user.id, req.body);
  res.status(201).json(session);
};

exports.end = async (req, res) => {
  const { completed, actualMin } = req.body;
  const session = await focusService.endSession(req.params.id, req.user.id, completed, actualMin);
  res.json(session);
};

exports.distractions = async (req, res) => {
  const result = await focusService.batchDistractions(req.params.id, req.user.id, req.body.attempts);
  res.status(201).json(result);
};

exports.stats = async (req, res) => {
  const stats = await focusService.getStats(req.user.id, req.query.days);
  res.json(stats);
};
