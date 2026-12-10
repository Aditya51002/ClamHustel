const fs = require('fs');
const file = 'api/src/modules/auth/auth.routes.js';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  "const asyncHandler = require('../../utils/asyncHandler');",
  "const asyncHandler = require('../../utils/asyncHandler');\nconst rateLimit = require('express-rate-limit');\n\nconst authLimiter = rateLimit({\n  windowMs: 15 * 60 * 1000,\n  max: 10,\n  keyGenerator: (req) => req.ip,\n  message: 'Too many auth requests from this IP, please try again later.'\n});"
);

code = code.replace(
  "router.post('/register', validate(registerSchema), asyncHandler(authController.register));",
  "router.post('/register', authLimiter, validate(registerSchema), asyncHandler(authController.register));"
);

code = code.replace(
  "router.post('/login', validate(loginSchema), asyncHandler(authController.login));",
  "router.post('/login', authLimiter, validate(loginSchema), asyncHandler(authController.login));"
);

fs.writeFileSync(file, code);
