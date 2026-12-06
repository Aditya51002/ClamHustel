const express = require('express');
const router = express.Router();
const controller = require('./dailyGoal.controller');
const { updateGoalSchema } = require('./dailyGoal.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .get(asyncHandler(controller.getTodayGoal))
  .patch(validate(updateGoalSchema), asyncHandler(controller.updateTarget));

module.exports = router;
