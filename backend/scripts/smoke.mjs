const baseUrl = (process.env.ZST_BASE_URL ?? 'https://api.zstlab.cyou').replace(/\/$/, '');
const apiKey = process.env.ZST_API_KEY ?? '';

if (!apiKey) {
  console.error('ZST_API_KEY is required. The script never accepts it as a command-line argument.');
  process.exit(2);
}

process.on('uncaughtException', failCleanly);
process.on('unhandledRejection', failCleanly);

function failCleanly(error) {
  console.error(`Contract smoke test failed: ${error?.message ?? 'unknown error'}`);
  process.exit(1);
}

async function get(path, params = {}) {
  const url = new URL(path, baseUrl);
  for (const [key, value] of Object.entries(params)) {
    if (value != null) url.searchParams.set(key, String(value));
  }

  let lastError;
  for (let attempt = 1; attempt <= 3; attempt += 1) {
    try {
      const response = await fetch(url, {
        headers: { 'x-api-key': apiKey, accept: 'application/json' },
        redirect: 'manual',
        signal: AbortSignal.timeout(25_000),
      });
      const body = await response.json();
      if (!response.ok || body.status === false) {
        throw new Error(
          `${path} failed with HTTP ${response.status} / API ${body.statusCode ?? 'unknown'}`,
        );
      }
      return body;
    } catch (error) {
      lastError = error;
      if (attempt < 3) await new Promise((resolve) => setTimeout(resolve, attempt * 500));
    }
  }
  throw new Error(`${path} could not be reached after 3 attempts: ${lastError?.message ?? 'unknown'}`);
}

function assert(condition, message) {
  if (!condition) throw new Error(message);
}

const results = [];

const trending = await get('/api/trending', { page: 0, perPage: 2 });
const subjects = trending.data?.subjectList ?? [];
assert(subjects.length > 0, '/api/trending returned no subjects');
assert(subjects[0].subjectId && subjects[0].detailPath, 'Trending item lacks resolver IDs');
results.push({ endpoint: '/api/trending', status: 'ok', items: subjects.length });

const hot = await get('/api/hot-movies-series');
assert(Array.isArray(hot.data?.movie), '/api/hot-movies-series movie list missing');
assert(Array.isArray(hot.data?.tv), '/api/hot-movies-series TV list missing');
results.push({
  endpoint: '/api/hot-movies-series',
  status: 'ok',
  movies: hot.data.movie.length,
  series: hot.data.tv.length,
});

const queryTitle = subjects[0].title;
const search = await get('/api/search', { query: queryTitle, page: 1, perPage: 3 });
const searchItems = search.data?.items ?? [];
assert(Array.isArray(searchItems), '/api/search items missing');
assert(
  searchItems.every((item) => item.detailPath == null || item.subjectId),
  '/api/search returned detailPath without subjectId',
);
results.push({ endpoint: '/api/search', status: 'ok', items: searchItems.length });

const selected = subjects[0];
const details = await get('/api/item-details', {
  subjectId: selected.subjectId,
  detailPath: selected.detailPath,
});
assert(details.data?.subject, '/api/item-details subject missing');
results.push({
  endpoint: '/api/item-details',
  status: 'ok',
  cast: details.data?.stars?.length ?? 0,
  seasons: details.data?.resource?.seasons?.length ?? 0,
});

const metadata = await get('/api/v1/moviebox/movies', { query: queryTitle, page: 1 });
assert(Array.isArray(metadata.data?.movies), 'Metadata movies list missing');
results.push({
  endpoint: '/api/v1/moviebox/movies',
  status: 'ok',
  items: metadata.data.movies.length,
});

if (process.env.INCLUDE_MEDIA_RESOLVER === 'true') {
  const media = await get('/api/media', {
    subjectId: selected.subjectId,
    detailPath: selected.detailPath,
    season: selected.subjectType === 2 ? 1 : 0,
    episode: selected.subjectType === 2 ? 1 : 0,
  });
  const payloads = [media.data?.downloads?.data, media.data?.subtitles?.data].filter(Boolean);
  const sourceCount = payloads.flatMap((payload) => payload.downloads ?? []).length;
  const captionCount = payloads.flatMap((payload) => payload.captions ?? []).length;
  assert(sourceCount > 0, '/api/media returned no sources');
  results.push({ endpoint: '/api/media', status: 'ok', sources: sourceCount, captions: captionCount });
} else {
  results.push({ endpoint: '/api/media', status: 'skipped', reason: 'set INCLUDE_MEDIA_RESOLVER=true' });
}

console.table(results);
console.log('Contract smoke test passed. No media URLs or credentials were printed.');
