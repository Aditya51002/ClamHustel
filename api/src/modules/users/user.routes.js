const express = require('express');
const router = express.Router();
const userController = require('./user.controller');
const { updateMeSchema } = require('./user.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.route('/me')
  .get(asyncHandler(userController.getMe))
  .patch(validate(updateMeSchema), asyncHandler(userController.updateMe))
  .delete(asyncHandler(userController.deleteMe));

module.exports = router;
