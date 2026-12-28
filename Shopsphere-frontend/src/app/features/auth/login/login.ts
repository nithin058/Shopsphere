import { ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../../core/auth/auth.service';
import { CartStateService } from '../../../core/services/cart-state.service';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="auth-wrap">
      <div class="auth-card">
        <div class="auth-head">
          <a routerLink="/" class="auth-brand">ShopSphere</a>
          <h1>Sign in to your account</h1>
          <p>Access your orders, vendor store, or admin console.</p>
        </div>

        @if (auth.notice()) {
          <div class="auth-alert info">{{ auth.notice() }}</div>
        }
        @if (error) {
          <div class="auth-alert err">{{ error }}</div>
        }

        <form (ngSubmit)="submit()" #f="ngForm" class="auth-form">
          <label>
            Email address
            <input type="email" name="email" [(ngModel)]="email" required placeholder="you@example.com" class="ss-input" />
          </label>
          <label>
            Password
            <input type="password" name="password" [(ngModel)]="password" required placeholder="Enter password" class="ss-input" />
          </label>

          <div class="auth-row">
            <a routerLink="/forgot-password">Forgot password?</a>
          </div>

          <button type="submit" class="ss-btn ss-btn-primary auth-submit" [disabled]="loading || f.invalid">
            {{ loading ? 'Signing in...' : 'Sign In' }}
          </button>
        </form>

        @if (googleEnabled) {
          <div class="auth-sep"><span>or</span></div>
          <a [href]="googleUrl" class="ss-btn ss-btn-secondary auth-submit auth-google">
            Continue with Google
          </a>
        }

        <p class="auth-foot">
          New to ShopSphere? <a routerLink="/register">Create an account</a>
        </p>
      </div>
    </div>
  `,
  styles: [`
    .auth-wrap{min-height:calc(100vh - 140px);display:flex;align-items:center;justify-content:center;padding:32px 16px}
    .auth-card{width:100%;max-width:420px;background:#fff;border:1px solid var(--ss-border);border-radius:14px;padding:28px;box-shadow:var(--ss-shadow-sm)}
    .auth-head{text-align:center;margin-bottom:20px}
    .auth-brand{display:inline-block;font-weight:800;font-size:20px;color:var(--ss-primary);text-decoration:none;margin-bottom:8px}
    .auth-head h1{font-size:22px;margin:0 0 6px;color:var(--ss-text)}
    .auth-head p{font-size:13px;color:var(--ss-text-muted);margin:0}
    .auth-form{display:flex;flex-direction:column;gap:14px}
    .auth-form label{display:flex;flex-direction:column;gap:6px;font-size:13px;font-weight:600;color:var(--ss-text-body)}
    .auth-row{display:flex;justify-content:flex-end;font-size:13px}
    .auth-row a,.auth-foot a{color:var(--ss-primary);text-decoration:none;font-weight:600}
    .auth-submit{width:100%;justify-content:center;padding:10px 16px;text-decoration:none}
    .auth-alert{padding:10px 12px;border-radius:8px;font-size:13px;margin-bottom:14px}
    .auth-alert.err{background:#fef2f2;color:#b91c1c;border:1px solid #fecaca}
    .auth-alert.info{background:#eff6ff;color:#1d4ed8;border:1px solid #bfdbfe}
    .auth-sep{text-align:center;margin:16px 0;font-size:12px;color:var(--ss-text-muted)}
    .auth-foot{text-align:center;font-size:13px;color:var(--ss-text-muted);margin:18px 0 0}
  `]
})
export class LoginComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly cartState = inject(CartStateService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly cdr = inject(ChangeDetectorRef);

  email = '';
  password = '';
  loading = false;
  error = '';
  googleEnabled = false;
  googleUrl = '';

  ngOnInit(): void {
    this.auth.getOAuth2Providers().subscribe({
      next: (p) => {
        this.googleEnabled = p.google;
        if (p.google && p.googleAuthorizationUrl) {
          const origin = environment.apiUrl.replace(/\/api\/v1\/?$/, '');
          this.googleUrl = `${origin}${p.googleAuthorizationUrl}`;
        }
        this.cdr.markForCheck();
      },
      error: () => { /* Hide Google button gracefully */ }
    });
  }

  submit(): void {
    if (this.loading) return;
    this.error = '';
    this.loading = true;
    this.auth.clearNotice();

    this.auth.login({ email: this.email.trim(), password: this.password }).subscribe({
      next: (res) => {
        this.loading = false;
        if (res.user.role === 'CUSTOMER') {
          this.cartState.refresh();
        }
        const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
        const target = returnUrl && returnUrl.startsWith('/') && !returnUrl.startsWith('//')
          ? returnUrl
          : this.auth.defaultRouteForRole(res.user.role);
        this.router.navigateByUrl(target);
      },
      error: (err: HttpErrorResponse) => {
        this.loading = false;
        this.error = err.error?.detail || 'Invalid email or password.';
        this.cdr.markForCheck();
      }
    });
  }
}
