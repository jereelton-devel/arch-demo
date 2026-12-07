import { HttpErrorResponse } from '@angular/common/http';
import { I18n } from '../i18n/i18n';

/** Error of the simulator ({errorCode, message}) or of the network (status 0). */
export interface ApiError {
  status: number;
  errorCode?: number;
}

export function toApiError(error: unknown): ApiError {
  if (error instanceof HttpErrorResponse) {
    const body = error.error;
    const errorCode = body && typeof body === 'object' && typeof body.errorCode === 'number' ? body.errorCode : undefined;
    return { status: error.status, errorCode };
  }
  return { status: -1 };
}

/** Message for the user: the text of the errorCode, or a generic one. */
export function errorMessage(i18n: I18n, error: unknown): string {
  const apiError = toApiError(error);
  if (apiError.status === 0) {
    return i18n.t('error.network');
  }
  const key = `error.${apiError.errorCode}`;
  return apiError.errorCode != null && i18n.has(key) ? i18n.t(key) : i18n.t('error.generic');
}
