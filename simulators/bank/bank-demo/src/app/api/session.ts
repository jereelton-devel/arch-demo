import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../environments/environment';
import { SessionStore } from './session-store';

/** Sends the token of the session to the bank; an ended session (14003) goes back to the login. */
export const sessionInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(environment.bankApiUrl)) {
    return next(request);
  }
  const store = inject(SessionStore);
  const router = inject(Router);
  const token = store.token();
  const sent = token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request;
  return next(sent).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && error.error?.errorCode === 14003) {
        store.end();
        void router.navigate(['/login'], { queryParams: { expired: 1 } });
      }
      return throwError(() => error);
    }),
  );
};

/** Pages of the account: only with a session. */
export const sessionGuard: CanActivateFn = () =>
  inject(SessionStore).loggedIn() ? true : inject(Router).createUrlTree(['/login']);
