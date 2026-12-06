const express = require('express');
const router = express.Router();
const controller = require('./task.controller');
const { createTaskSchema, updateTaskSchema, getTasksSchema } = require('./task.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .post(validate(createTaskSchema), asyncHandler(controller.create))
  .get(validate(getTasksSchema), asyncHandler(controller.getAll));

router.route('/:id')
  .patch(validate(updateTaskSchema), asyncHandler(controller.update))
  .delete(asyncHandler(controller.remove));

module.exports = router;
