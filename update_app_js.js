const fs = require('fs');
const file = 'api/src/app.js';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  `// Rate Limiting
const limiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 100,
  keyGenerator: (req) => {
    // limit authenticated users by verified user ID
    if (req.user && req.user.id) {
        return req.user.id;
    }
    return req.ip;
  },
  message: 'Too many requests, please try again later.'
});
app.use('/api', limiter);

// Routes`,
  `// Rate Limiting
const limiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 100,
  keyGenerator: (req) => {
    // Decode token if it exists (auth middleware runs after this)
    const authHeader = req.headers.authorization;
    if (authHeader && authHeader.startsWith('Bearer ')) {
      const token = authHeader.substring(7);
      try {
        const decoded = require('jsonwebtoken').decode(token);
        if (decoded && decoded.id) {
          return decoded.id;
        }
      } catch (e) {}
    }
    return req.ip;
  },
  message: 'Too many requests, please try again later.'
});
app.use('/api', limiter);

// Routes`
);

fs.writeFileSync(file, code);
