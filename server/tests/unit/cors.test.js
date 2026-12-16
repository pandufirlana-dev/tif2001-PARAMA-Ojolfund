const { parseOrigins, buildCorsOptions } = require('../../src/config/cors');

describe('buildCorsOptions', () => {
  it('produksi tanpa origin → CORS ditutup', () => {
    expect(buildCorsOptions({ NODE_ENV: 'production' })).toEqual({ origin: false });
  });
  it('development tanpa origin → default terbuka', () => {
    expect(buildCorsOptions({ NODE_ENV: 'development' })).toEqual({});
  });
  it('memakai daftar origin dari env', () => {
    const o = buildCorsOptions({ CORS_ORIGINS: 'https://a.app, https://b.app' });
    expect(o.origin).toEqual(['https://a.app', 'https://b.app']);
  });
  it('mengabaikan entri kosong', () => {
    expect(parseOrigins(' ,https://a.app,, ')).toEqual(['https://a.app']);
  });
});