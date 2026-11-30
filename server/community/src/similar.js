// How close two ideas are (Chris, Nov 29): a new idea that is close to one already posted is offered a combine, a near-exact
// copy is combined by the server, and an idea that matches one the player already opened is refused.
//
// Closeness is the share of meaningful words two ideas have in common (title and text together, small words and word endings
// ignored), from 0 to 1. The same title, ignoring case and punctuation, counts as 1. Ideas under MIN_WORDS meaningful
// words are only compared by title.

// at or above: the server combines it on its own
export const SAME_IDEA = 0.85;
// at or above: the player is asked whether to combine, and an idea they already opened is refused
export const CLOSE_IDEA = 0.5;
// ideas with fewer meaningful words than this are too short to compare; only the same title counts for them
export const MIN_WORDS = 4;

const SMALL = new Set(('a an the and or but if then so of to in on at by for with from as is are be been was were it its this that these those ' +
  'i me my we our you your he she they them their his her add adds added make makes more less new can could should would will just ' +
  'like some any all also very really there here what when which who how than into out up down about over get gets got have has had do does ' +
  'idea ideas feature features suggestion suggest game player players please think want would')
  .split(' '));

function stem(w) {
  for (const end of ['ing', 'ies', 'es', 'ed', 's']) {
    if (w.length > end.length + 2 && w.endsWith(end)) return end === 'ies' ? w.slice(0, -3) + 'y' : w.slice(0, -end.length);
  }
  return w;
}

export function words(text) {
  return new Set(String(text || '').toLowerCase().replace(/[^a-z0-9\s]/g, ' ').split(/\s+/)
    .filter((w) => w && !SMALL.has(w)).map(stem).filter((w) => w.length > 1));
}

const plainTitle = (t) => String(t || '').toLowerCase().replace(/[^a-z0-9]/g, '');

export function closeness(a, b) {
  if (plainTitle(a.title) && plainTitle(a.title) === plainTitle(b.title)) return 1;
  const x = words(`${a.title} ${a.body}`), y = words(`${b.title} ${b.body}`);
  if (x.size < MIN_WORDS || y.size < MIN_WORDS) return 0;
  let both = 0;
  for (const w of x) if (y.has(w)) both++;
  return both / (x.size + y.size - both);
}

// the closest idea in the list and how close it is, or null when the list is empty
export function closest(idea, list) {
  let best = null;
  for (const other of list) {
    const c = closeness(idea, other);
    if (!best || c > best.closeness) best = { idea: other, closeness: c };
  }
  return best;
}
