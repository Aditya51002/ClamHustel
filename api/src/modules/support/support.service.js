const axios = require('axios');
const SupportResource = require('./supportResource.model');
const config = require('../../config');
const AppError = require('../../utils/AppError');

// In-memory cache for nearby searches (simple 24h)
const nearbyCache = new Map();

exports.getHelplines = async (country) => {
  return await SupportResource.find({ country }).lean();
};

exports.getNearby = async (lat, lng, radiusM) => {
  // Round to 3 decimal places (~110m) for cache keys
  const latKey = lat.toFixed(3);
  const lngKey = lng.toFixed(3);
  const cacheKey = `${latKey},${lngKey},${radiusM}`;
  
  if (nearbyCache.has(cacheKey)) {
    const cached = nearbyCache.get(cacheKey);
    if (Date.now() - cached.timestamp < config.SUPPORT_CACHE_TTL_MS) {
      return cached.data;
    }
    nearbyCache.delete(cacheKey);
  }
  
  const query = `
    [out:json][timeout:10];
    (
      node["amenity"="clinic"](around:${radiusM},${lat},${lng});
      node["healthcare"="counselling"](around:${radiusM},${lat},${lng});
      node["healthcare"="psychotherapist"](around:${radiusM},${lat},${lng});
    );
    out body;
    >;
    out skel qt;
  `;
  
  try {
    const response = await axios.post(config.OVERPASS_API_URL, query, {
      headers: { 'Content-Type': 'text/plain' }
    });
    
    const elements = response.data.elements || [];
    const results = elements.filter(e => e.tags && e.tags.name).map(e => ({
      name: e.tags.name,
      phone: e.tags.phone || e.tags['contact:phone'] || null,
      address: e.tags['addr:street'] ? `${e.tags['addr:housenumber'] || ''} ${e.tags['addr:street']}`.trim() : null,
      lat: e.lat,
      lon: e.lon
    }));
    
    nearbyCache.set(cacheKey, { timestamp: Date.now(), data: results });
    return results;
  } catch (error) {
    console.error('Overpass API Error:', error.message);
    // If Overpass fails, return empty gracefully rather than breaking
    return [];
  }
};
