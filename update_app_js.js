const fs = require('fs');
const file = 'api/src/app.js';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  `// Rate Limiting
const limiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 100,
  message: 'Too many requests from this IP, please try again later.'
});
app.use('/api', limiter);`,
  `// Trust proxy - Exact hop count needed (e.g. 1 for Heroku/Render)
app.set('trust proxy', 1);

// Rate Limiting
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
app.use('/api', limiter);`
);

fs.writeFileSync(file, code);
