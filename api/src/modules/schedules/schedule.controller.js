const scheduleService = require('./schedule.service');
const AppError = require('../../utils/AppError');

exports.create = async (req, res) => {
  const session = await scheduleService.create(req.user.id, req.body);
  res.status(201).json(session);
};

exports.getByDateRange = async (req, res) => {
  const { from, to } = req.query;
  const sessions = await scheduleService.getByDateRange(req.user.id, from, to);
  res.json({ sessions });
};

exports.update = async (req, res) => {
  const session = await scheduleService.update(req.params.id, req.user.id, req.body);
  if (!session) throw new AppError('Session not found', 404, 'NOT_FOUND');
  res.json(session);
};

exports.remove = async (req, res) => {
  const session = await scheduleService.remove(req.params.id, req.user.id);
  if (!session) throw new AppError('Session not found', 404, 'NOT_FOUND');
  res.status(204).send();
};

exports.generate = async (req, res) => {
  const { horizonDays, availability } = req.body;
  const preview = await scheduleService.generateAiPreview(req.user.id, horizonDays, availability);
  res.json({ preview });
};

exports.accept = async (req, res) => {
  const sessions = await scheduleService.acceptSessions(req.user.id, req.body.sessions);
  res.status(201).json({ sessions });
};
