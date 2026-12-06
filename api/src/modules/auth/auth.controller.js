const authService = require('./auth.service');

exports.register = async (req, res) => {
  const result = await authService.register(req.body);
  res.status(201).json(result);
};

exports.login = async (req, res) => {
  const result = await authService.login(req.body);
  res.json(result);
};

exports.refresh = async (req, res) => {
  const result = await authService.refresh(req.body.refreshToken);
  res.json(result);
};

exports.logout = async (req, res) => {
  await authService.logout(req.body.refreshToken);
  res.status(204).send();
};
