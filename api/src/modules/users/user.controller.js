const userService = require('./user.service');

exports.getMe = async (req, res) => {
  const user = await userService.getMe(req.user.id);
  res.json({ user });
};

exports.updateMe = async (req, res) => {
  const user = await userService.updateMe(req.user.id, req.body);
  res.json({ user });
};

exports.deleteMe = async (req, res) => {
  await userService.deleteMe(req.user.id);
  res.status(204).send();
};
