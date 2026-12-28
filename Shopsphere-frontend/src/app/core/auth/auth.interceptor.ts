import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

const PUBLIC_AUTH_PATHS = [
  '/auth/login',
  '/auth/register/customer',
  '/auth/register/vendor',
  '/auth/refresh',
  '/auth/logout',
  '/auth/password/forgot',
  '/auth/password/verify-otp',
  '/auth/password/reset',
  '/auth/oauth2/providers'
];

/**
 * Functional HTTP interceptor for ShopSphere API calls:
 *  - Attaches Authorization: Bearer <accessToken> to ShopSphere backend requests
 *  - On 401 Unauthorized, refreshes the JWT pair ONCE (deduplicated) and retries the request
 *  - On refresh failure, clears session and navigates to /login
 *  - On 403 Forbidden, shows a friendly notice without dropping the user's session
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const isApiCall = req.url.startsWith(environment.apiUrl);
  const isPublicAuth = PUBLIC_AUTH_PATHS.some((p) => req.url.includes(p));

  const token = auth.accessToken();
  const outgoing = isApiCall && !isPublicAuth && token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || !isApiCall || isPublicAuth) {
        return throwError(() => error);
      }

      if (error.status === 401 && token && auth.getRefreshToken()) {
        return auth.refreshTokens().pipe(
          switchMap((refreshed) =>
            next(req.clone({
              setHeaders: { Authorization: `Bearer ${refreshed.accessToken}` }
            }))
          ),
          catchError((refreshErr) => {
            auth.setNotice('Your session has expired. Please sign in again.');
            router.navigate(['/login'], { queryParams: { returnUrl: router.url } });
            return throwError(() => refreshErr);
          })
        );
      }

      if (error.status === 403) {
        auth.setNotice(error.error?.detail || 'You do not have permission to perform that action.');
      }

      return throwError(() => error);
    })
  );
};
