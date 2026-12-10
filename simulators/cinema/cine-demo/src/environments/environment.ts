/**
 * Configuration of the Cine Demo app (spec 034). Compiled into the build: the values here are the local
 * demonstration ones (simulator on port 33010).
 */
export const environment = {
  /** Base of the simulator: the API (X-Api-Key) is under /api, the public checkout under /checkout. */
  simulatorBaseUrl: 'http://localhost:33010/partner-simulator',
  /** Prefill of the back-office access (demonstration key of the simulator). */
  demoApiKey: 'cine-demo-api-key-0001',
};
