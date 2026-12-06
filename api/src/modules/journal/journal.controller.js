const journalService = require('./journal.service');
const AppError = require('../../utils/AppError');

exports.createJournal = async (req, res) => {
  const result = await journalService.createJournal(req.user.id, req.body);
  res.status(201).json(result);
};

exports.updateJournal = async (req, res) => {
  const result = await journalService.updateJournal(req.params.id, req.user.id, req.body);
  if (!result) throw new AppError('Journal entry not found', 404, 'NOT_FOUND');
  res.json(result);
};

exports.deleteJournal = async (req, res) => {
  const result = await journalService.deleteJournal(req.params.id, req.user.id);
  if (!result) throw new AppError('Journal entry not found', 404, 'NOT_FOUND');
  res.status(204).send();
};

exports.getJournals = async (req, res) => {
  const { cursor, limit } = req.query;
  const result = await journalService.getJournals(req.user.id, cursor, limit);
  res.json(result);
};
