const bcrypt = require('bcrypt');
const jwt = require('jsonwebtoken');
const crypto = require('crypto');
const User = require('../users/user.model');
const RefreshToken = require('./refreshToken.model');
const config = require('../../config');
const AppError = require('../../utils/AppError');

const hashToken = (token) => crypto.createHash('sha256').update(token).digest('hex');

const generateTokens = async (userId) => {
  const accessToken = jwt.sign({ id: userId.toString() }, config.JWT_ACCESS_SECRET, { expiresIn: config.JWT_ACCESS_TTL });
  const refreshToken = crypto.randomBytes(40).toString('hex');
  const tokenHash = hashToken(refreshToken);

  const expiresAt = new Date();
  expiresAt.setDate(expiresAt.getDate() + 7); // Default 7d refresh token life in db

  await RefreshToken.create({ userId, tokenHash, expiresAt });

  return { accessToken, refreshToken };
};

exports.register = async (data) => {
  const existingUser = await User.findOne({ email: data.email });
  if (existingUser) {
    throw new AppError('Email already in use', 400, 'BAD_REQUEST');
  }

  // Validate password length based on config
  if (data.password.length < config.PASSWORD_MIN_LENGTH) {
    throw new AppError(`Password must be at least ${config.PASSWORD_MIN_LENGTH} characters`, 400, 'VALIDATION_ERROR');
  }

  const passwordHash = await bcrypt.hash(data.password, config.BCRYPT_SALT_ROUNDS);
  const user = await User.create({
    name: data.name,
    email: data.email,
    passwordHash
  });

  const tokens = await generateTokens(user._id);
  return { ...tokens, user };
};

exports.login = async ({ email, password }) => {
  const user = await User.findOne({ email });
  if (!user) throw new AppError('Invalid credentials', 401, 'UNAUTHORIZED');

  if (user.isLocked) {
    throw new AppError('Account is locked. Try again later.', 429, 'TOO_MANY_REQUESTS');
  }

  const isValid = await bcrypt.compare(password, user.passwordHash);
  if (!isValid) {
    user.loginAttempts += 1;
    if (user.loginAttempts >= config.LOGIN_MAX_FAILED_ATTEMPTS) {
      user.lockUntil = new Date(Date.now() + config.LOGIN_LOCK_MINUTES * 60 * 1000);
    }
    await user.save();
    throw new AppError('Invalid credentials', 401, 'UNAUTHORIZED');
  }

  // Successful login, reset lock
  user.loginAttempts = 0;
  user.lockUntil = undefined;
  await user.save();

  const tokens = await generateTokens(user._id);
  return { ...tokens, user };
};

exports.refresh = async (token) => {
  const tokenHash = hashToken(token);
  const rToken = await RefreshToken.findOne({ tokenHash });
  if (!rToken) throw new AppError('Invalid refresh token', 401, 'UNAUTHORIZED');

  if (rToken.expiresAt < new Date()) {
    await RefreshToken.deleteOne({ _id: rToken._id });
    throw new AppError('Refresh token expired', 401, 'UNAUTHORIZED');
  }

  // Revoke old token (rotation)
  await RefreshToken.deleteOne({ _id: rToken._id });

  // Generate new ones
  return generateTokens(rToken.userId);
};

exports.logout = async (token) => {
  const tokenHash = hashToken(token);
  await RefreshToken.deleteOne({ tokenHash });
};
