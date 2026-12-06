const subjectService = require('./subject.service');
const AppError = require('../../utils/AppError');

exports.create = async (req, res) => {
  const subject = await subjectService.create(req.user.id, req.body);
  res.status(201).json(subject);
};

exports.getAll = async (req, res) => {
  const subjects = await subjectService.getAll(req.user.id);
  res.json({ subjects });
};

exports.update = async (req, res) => {
  const subject = await subjectService.update(req.params.id, req.user.id, req.body);
  if (!subject) throw new AppError('Subject not found', 404, 'NOT_FOUND');
  res.json(subject);
};

exports.remove = async (req, res) => {
  const subject = await subjectService.remove(req.params.id, req.user.id);
  if (!subject) throw new AppError('Subject not found', 404, 'NOT_FOUND');
  res.status(204).send();
};
