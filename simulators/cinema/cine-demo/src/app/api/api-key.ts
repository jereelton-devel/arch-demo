import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../environments/environment';

const STORAGE_KEY = 'cine-demo.api-key';

/** Back-office access key (X-Api-Key), only in this tab (sessionStorage). */
@Injectable({ providedIn: 'root' })
export class ApiKeyStore {
  get(): string | null {
    return sessionStorage.getItem(STORAGE_KEY);
  }

  set(key: string): void {
    sessionStorage.setItem(STORAGE_KEY, key.trim());
  }

  clear(): void {
    sessionStorage.removeItem(STORAGE_KEY);
  }
}

/**
 * Adds X-Api-Key to the simulator API calls, and X-Back-Office so that the faults injected for the platform calls
 * are not applied to (nor consumed by) this screen. A 401 sends back to the access screen.
 */
export const apiKeyInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(`${environment.simulatorBaseUrl}/api/`)) {
    return next(request);
  }
  const store = inject(ApiKeyStore);
  const router = inject(Router);
  const key = store.get();
  const withKey = request.clone({
    setHeaders: { ...(key ? { 'X-Api-Key': key } : {}), 'X-Back-Office': 'true' },
  });
  return next(withKey).pipe(catchError((error: unknown) => {
    if (error instanceof HttpErrorResponse && error.status === 401 && key) {
      store.clear();
      void router.navigate(['/admin/login'], { queryParams: { next: router.url } });
    }
    return throwError(() => error);
  }));
};

/** Back-office routes need the access key. */
export const apiKeyGuard: CanActivateFn = (_route, state) => {
  const store = inject(ApiKeyStore);
  return store.get() ? true : inject(Router).createUrlTree(['/admin/login'], { queryParams: { next: state.url } });
};
