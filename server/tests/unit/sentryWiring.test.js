describe('instrument (Sentry)', () => {
  const OLD = process.env.SENTRY_DSN;
  afterEach(() => {
    if (OLD === undefined) delete process.env.SENTRY_DSN;
    else process.env.SENTRY_DSN = OLD;
    jest.resetModules();
  });

  it('tidak crash dan tetap export Sentry saat SENTRY_DSN kosong', () => {
    delete process.env.SENTRY_DSN;
    const warn = jest.spyOn(console, 'warn').mockImplementation(() => {});
    const Sentry = require('../../src/instrument');
    expect(typeof Sentry.captureException).toBe('function');
    expect(warn).toHaveBeenCalled();
    warn.mockRestore();
  });
});
