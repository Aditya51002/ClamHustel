const express = require('express');
const router = express.Router();
const controller = require('./schedule.controller');
const { createSessionSchema, generateScheduleSchema, acceptScheduleSchema } = require('./schedule.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .post(validate(createSessionSchema), asyncHandler(controller.create))
  .get(asyncHandler(controller.getByDateRange));

router.post('/generate', validate(generateScheduleSchema), asyncHandler(controller.generate));
router.post('/accept', validate(acceptScheduleSchema), asyncHandler(controller.accept));

router.route('/:id')
  .patch(asyncHandler(controller.update))
  .delete(asyncHandler(controller.remove));

module.exports = router;
