import { mediaKind } from './media';

describe('mediaKind (spec 036, same rule as the app)', () => {
  it('tells image, animation and video by the extension', () => {
    expect(mediaKind('http://m/banners/a.png')).toBe('image');
    expect(mediaKind('http://m/banners/a.webp?v=1')).toBe('image');
    expect(mediaKind('http://m/banners/a.GIF')).toBe('animation');
    expect(mediaKind('http://m/banners/a.webm')).toBe('video');
    expect(mediaKind('http://m/banners/a.mp4#t=2')).toBe('video');
  });

  it('nothing to show without a URL', () => {
    expect(mediaKind('')).toBe('none');
    expect(mediaKind('   ')).toBe('none');
    expect(mediaKind(null)).toBe('none');
  });
});
