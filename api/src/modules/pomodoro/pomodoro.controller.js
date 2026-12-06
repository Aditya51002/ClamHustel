const pomodoroService = require('./pomodoro.service');

exports.create = async (req, res) => {
  const session = await pomodoroService.createSession(req.user.id, req.body);
  res.status(201).json(session);
};

exports.getAll = async (req, res) => {
  const sessions = await pomodoroService.getSessions(req.user.id);
  res.json({ sessions });
};
