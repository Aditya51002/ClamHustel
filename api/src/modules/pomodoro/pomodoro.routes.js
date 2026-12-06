const express = require('express');
const router = express.Router();
const controller = require('./pomodoro.controller');
const { createPomodoroSchema } = require('./pomodoro.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .post(validate(createPomodoroSchema), asyncHandler(controller.create))
  .get(asyncHandler(controller.getAll));

module.exports = router;
