/**
 * Configuration of the Banco Demo app (spec 042). Compiled into the build: the values here are the local
 * demonstration ones (BANK-SIMULATOR on port 33020).
 */
export const environment = {
  /** API of the simulated bank. */
  bankApiUrl: 'http://localhost:33020/bank-simulator/api',
  /** Prefill of the login (demo account of Maria Silva; the password is not prefilled). */
  demoBranch: '0001',
  demoAccount: '12345-6',
};
