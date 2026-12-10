const express = require('express');
const router = express.Router();
const controller = require('./subject.controller');
const { createSubjectSchema, updateSubjectSchema } = require('./subject.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/')
  .post(validate(createSubjectSchema), asyncHandler(controller.create))
  .get(asyncHandler(controller.getAll));

router.route('/:id')
  .patch(validate(updateSubjectSchema), asyncHandler(controller.update))
  .delete(asyncHandler(controller.remove));

module.exports = router;
