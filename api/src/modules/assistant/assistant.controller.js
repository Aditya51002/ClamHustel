const assistantService = require('./assistant.service');

exports.chat = async (req, res) => {
  const result = await assistantService.chat(req.user.id, req.body.message);
  res.json(result);
};
