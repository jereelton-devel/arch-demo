/** Kind of a banner media by the extension of the URL (same rule as the CineGate app, spec 036 R7). */
export function mediaKind(url: string | null | undefined): 'image' | 'animation' | 'video' | 'none' {
  const value = (url ?? '').trim();
  if (!value) {
    return 'none';
  }
  let path = value.toLowerCase();
  try {
    path = new URL(value).pathname.toLowerCase();
  } catch {
    /* not absolute: the server refuses it (9022); preview by the text */
  }
  if (path.endsWith('.mp4') || path.endsWith('.webm')) {
    return 'video';
  }
  return path.endsWith('.gif') ? 'animation' : 'image';
}
