const taskService = require('./task.service');
const AppError = require('../../utils/AppError');

exports.create = async (req, res) => {
  const task = await taskService.create(req.user.id, req.body);
  res.status(201).json(task);
};

exports.getAll = async (req, res) => {
  const tasks = await taskService.getAll(req.user.id, req.query);
  res.json({ tasks });
};

exports.update = async (req, res) => {
  const task = await taskService.update(req.params.id, req.user.id, req.body);
  if (!task) throw new AppError('Task not found', 404, 'NOT_FOUND');
  res.json(task);
};

exports.remove = async (req, res) => {
  const task = await taskService.remove(req.params.id, req.user.id);
  if (!task) throw new AppError('Task not found', 404, 'NOT_FOUND');
  res.status(204).send();
};
