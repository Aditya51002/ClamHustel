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
  const result = await scheduleService.generateAiPreview(req.user.id, req.body);
  res.status(201).json(result);
};

exports.accept = async (req, res) => {
  const sessions = await scheduleService.acceptSessions(req.user.id, req.body.sessions);
  res.status(201).json({ sessions });
};

exports.listPlans = async (req, res) => {
  const plans = await scheduleService.listPlans(req.user.id);
  res.json({ plans });
};

exports.getPlan = async (req, res) => {
  const plan = await scheduleService.getPlanById(req.params.planId, req.user.id);
  res.json({ plan });
};

exports.updateDraftPlan = async (req, res) => {
  const plan = await scheduleService.updateDraftPlan(req.params.planId, req.user.id, req.body);
  res.json({ plan });
};

exports.acceptPlan = async (req, res) => {
  const result = await scheduleService.acceptDraftPlan(
    req.params.planId,
    req.user.id,
    req.body?.sessions || null
  );
  res.status(201).json(result);
};

exports.rejectPlan = async (req, res) => {
  const plan = await scheduleService.rejectDraftPlan(req.params.planId, req.user.id);
  res.json({ plan });
};

exports.startSession = async (req, res) => {
  const session = await scheduleService.startSession(req.params.id, req.user.id, req.body || {});
  res.json({ session });
};

exports.completeSession = async (req, res) => {
  const result = await scheduleService.completeSession(req.params.id, req.user.id, req.body || {});
  res.json(result);
};

exports.missSession = async (req, res) => {
  const session = await scheduleService.missSession(req.params.id, req.user.id);
  res.json({ session });
};

exports.cancelSession = async (req, res) => {
  const session = await scheduleService.cancelSession(req.params.id, req.user.id);
  res.json({ session });
};

exports.rescheduleSession = async (req, res) => {
  const session = await scheduleService.rescheduleSession(req.params.id, req.user.id, req.body);
  res.json({ session });
};

exports.extendSession = async (req, res) => {
  const result = await scheduleService.extendSession(req.params.id, req.user.id, req.body);
  res.json(result);
};

exports.getSessionReward = async (req, res) => {
  const reward = await scheduleService.getSessionReward(req.params.id, req.user.id);
  res.json(reward);
};

exports.getAccountabilitySummary = async (req, res) => {
  const summary = await scheduleService.getAccountabilitySummary(req.user.id, req.query?.date || null);
  res.json(summary);
};
