import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, catchError, finalize, shareReplay, tap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AuthUser,
  CustomerRegisterRequest,
  LoginRequest,
  LoginResponse,
  MessageResponse,
  OAuth2ProvidersResponse,
  UserRole,
  VendorRegisterRequest,
  VerifyOtpResponse
} from './auth.model';

interface StoredSession {
  accessToken: string;
  refreshToken: string;
  user: AuthUser | null;
}

const STORAGE_KEY = 'shopsphere_auth_session';

/**
 * Centralized authentication state & API client backed by Spring Boot JWT endpoints.
 * Uses Angular signals so zoneless change detection updates headers, badges, and routes immediately.
 *
 * Note: Storing refresh tokens in localStorage fits this localhost SPA setup.
 * High-security production deployments typically move refresh tokens into HttpOnly; Secure; SameSite cookies.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly authUrl = `${environment.apiUrl}/auth`;

  private readonly _user = signal<AuthUser | null>(null);
  private readonly _accessToken = signal<string | null>(null);
  private readonly _refreshToken = signal<string | null>(null);
  private readonly _notice = signal<string>('');

  private refreshInFlight$: Observable<LoginResponse> | null = null;

  readonly user = this._user.asReadonly();
  readonly accessToken = this._accessToken.asReadonly();
  readonly notice = this._notice.asReadonly();

  readonly isAuthenticated = computed(() => !!this._accessToken() && !!this._user());
  readonly userId = computed(() => this._user()?.id ?? null);
  readonly vendorId = computed(() => this._user()?.vendorId ?? null);
  readonly role = computed<UserRole | null>(() => this._user()?.role ?? null);
  readonly isCustomer = computed(() => this._user()?.role === 'CUSTOMER');
  readonly isVendor = computed(() => this._user()?.role === 'VENDOR');
  readonly isAdmin = computed(() => this._user()?.role === 'ADMIN');

  constructor() {
    this.restoreSession();
  }

  login(request: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.authUrl}/login`, request).pipe(
      tap((res) => this.storeSession(res.accessToken, res.refreshToken, res.user))
    );
  }

  registerCustomer(request: CustomerRegisterRequest): Observable<AuthUser> {
    return this.http.post<AuthUser>(`${this.authUrl}/register/customer`, request);
  }

  registerVendor(request: VendorRegisterRequest): Observable<AuthUser> {
    return this.http.post<AuthUser>(`${this.authUrl}/register/vendor`, request);
  }

  /**
   * Deduplicates concurrent 401 refresh requests into one in-flight call so parallel
   * API calls do not accidentally trigger backend refresh-token reuse/replay revocation.
   */
  refreshTokens(): Observable<LoginResponse> {
    const rt = this._refreshToken();
    if (!rt) {
      this.clearSession();
      return throwError(() => new Error('No refresh token available.'));
    }

    if (!this.refreshInFlight$) {
      this.refreshInFlight$ = this.http
        .post<LoginResponse>(`${this.authUrl}/refresh`, { refreshToken: rt })
        .pipe(
          tap((res) => this.storeSession(res.accessToken, res.refreshToken, res.user)),
          catchError((err) => {
            this.clearSession();
            return throwError(() => err);
          }),
          finalize(() => {
            this.refreshInFlight$ = null;
          }),
          shareReplay(1)
        );
    }

    return this.refreshInFlight$;
  }

  logout(redirectToLogin = true): void {
    const rt = this._refreshToken();
    if (rt) {
      // Best-effort backend session-family revocation
      this.http.post(`${this.authUrl}/logout`, { refreshToken: rt }).subscribe({
        error: () => { /* Ignore network error during logout */ }
      });
    }
    this.clearSession();
    if (redirectToLogin) {
      this.router.navigate(['/login']);
    }
  }

  fetchMe(): Observable<AuthUser> {
    return this.http.get<AuthUser>(`${this.authUrl}/me`).pipe(
      tap((user) => {
        const at = this._accessToken();
        const rt = this._refreshToken();
        if (at && rt) {
          this.storeSession(at, rt, user);
        }
      })
    );
  }

  forgotPassword(email: string): Observable<MessageResponse> {
    return this.http.post<MessageResponse>(`${this.authUrl}/password/forgot`, { email });
  }

  verifyOtp(email: string, otp: string): Observable<VerifyOtpResponse> {
    return this.http.post<VerifyOtpResponse>(`${this.authUrl}/password/verify-otp`, { email, otp });
  }

  resetPassword(email: string, resetToken: string, newPassword: string): Observable<MessageResponse> {
    return this.http.post<MessageResponse>(`${this.authUrl}/password/reset`, {
      email, resetToken, newPassword
    });
  }

  getOAuth2Providers(): Observable<OAuth2ProvidersResponse> {
    return this.http.get<OAuth2ProvidersResponse>(`${this.authUrl}/oauth2/providers`);
  }

  setTokensFromOAuthCallback(accessToken: string, refreshToken: string): void {
    this.storeSession(accessToken, refreshToken, null);
  }

  getRefreshToken(): string | null {
    return this._refreshToken();
  }

  hasRole(...roles: UserRole[]): boolean {
    const current = this._user()?.role;
    return !!current && roles.includes(current);
  }

  defaultRouteForRole(role: UserRole | null): string {
    if (role === 'ADMIN') return '/admin/dashboard';
    if (role === 'VENDOR') return '/vendor/dashboard';
    return '/';
  }

  setNotice(message: string): void {
    this._notice.set(message);
    if (typeof window !== 'undefined' && message) {
      window.setTimeout(() => {
        if (this._notice() === message) {
          this._notice.set('');
        }
      }, 6000);
    }
  }

  clearNotice(): void {
    this._notice.set('');
  }

  clearSession(): void {
    this._accessToken.set(null);
    this._refreshToken.set(null);
    this._user.set(null);
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(STORAGE_KEY);
    }
  }

  private storeSession(accessToken: string, refreshToken: string, user: AuthUser | null): void {
    this._accessToken.set(accessToken);
    this._refreshToken.set(refreshToken);
    this._user.set(user);
    if (typeof localStorage !== 'undefined') {
      const payload: StoredSession = { accessToken, refreshToken, user };
      localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
    }
  }

  private restoreSession(): void {
    if (typeof localStorage === 'undefined') return;
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return;
      const parsed = JSON.parse(raw) as StoredSession;
      if (parsed?.accessToken && parsed?.refreshToken) {
        this._accessToken.set(parsed.accessToken);
        this._refreshToken.set(parsed.refreshToken);
        this._user.set(parsed.user ?? null);
      }
    } catch {
      localStorage.removeItem(STORAGE_KEY);
    }
  }
}
