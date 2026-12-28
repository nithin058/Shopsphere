import { ChangeDetectorRef, Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../../core/auth/auth.service';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="auth-wrap">
      <div class="auth-card">
        <div class="auth-head">
          <a routerLink="/" class="auth-brand">ShopSphere</a>
          <h1>Reset your password</h1>
          <p>Step {{ step }} of 3</p>
        </div>

        @if (error) { <div class="auth-alert err">{{ error }}</div> }
        @if (message) { <div class="auth-alert ok">{{ message }}</div> }

        @if (step === 1) {
          <form (ngSubmit)="sendOtp()" #f1="ngForm" class="auth-form">
            <label>Registered email <input type="email" name="email" [(ngModel)]="email" required class="ss-input" /></label>
            <button type="submit" class="ss-btn ss-btn-primary auth-submit" [disabled]="loading || f1.invalid">
              {{ loading ? 'Sending code...' : 'Send Verification Code' }}
            </button>
          </form>
        }

        @if (step === 2) {
          <form (ngSubmit)="confirmOtp()" #f2="ngForm" class="auth-form">
            <label>6-digit verification code <input type="text" name="otp" [(ngModel)]="otp" required pattern="^[0-9]{6}$" maxlength="6" class="ss-input" placeholder="123456" /></label>
            <button type="submit" class="ss-btn ss-btn-primary auth-submit" [disabled]="loading || f2.invalid">
              {{ loading ? 'Verifying...' : 'Verify Code' }}
            </button>
          </form>
        }

        @if (step === 3) {
          <form (ngSubmit)="submitReset()" #f3="ngForm" class="auth-form">
            <label>
              New password
              <input type="password" name="newPassword" [(ngModel)]="newPassword" required minlength="8" maxlength="72" class="ss-input" />
              <small class="hint">8–72 chars with uppercase, lowercase, digit, and special character.</small>
            </label>
            <button type="submit" class="ss-btn ss-btn-primary auth-submit" [disabled]="loading || f3.invalid">
              {{ loading ? 'Updating...' : 'Update Password' }}
            </button>
          </form>
        }

        <p class="auth-foot"><a routerLink="/login">← Back to Sign In</a></p>
      </div>
    </div>
  `,
  styles: [`
    .auth-wrap{min-height:calc(100vh - 140px);display:flex;align-items:center;justify-content:center;padding:32px 16px}
    .auth-card{width:100%;max-width:420px;background:#fff;border:1px solid var(--ss-border);border-radius:14px;padding:28px;box-shadow:var(--ss-shadow-sm)}
    .auth-head{text-align:center;margin-bottom:18px}
    .auth-brand{display:inline-block;font-weight:800;font-size:20px;color:var(--ss-primary);text-decoration:none;margin-bottom:6px}
    .auth-head h1{font-size:22px;margin:0 0 4px}
    .auth-head p{font-size:13px;color:var(--ss-text-muted);margin:0}
    .auth-form{display:flex;flex-direction:column;gap:12px}
    .auth-form label{display:flex;flex-direction:column;gap:5px;font-size:13px;font-weight:600;color:var(--ss-text-body)}
    .hint{font-weight:400;font-size:11px;color:var(--ss-text-muted)}
    .auth-submit{width:100%;justify-content:center;padding:10px 16px}
    .auth-alert{padding:10px 12px;border-radius:8px;font-size:13px;margin-bottom:12px}
    .auth-alert.err{background:#fef2f2;color:#b91c1c;border:1px solid #fecaca}
    .auth-alert.ok{background:#ecfdf5;color:#047857;border:1px solid #a7f3d0}
    .auth-foot{text-align:center;font-size:13px;margin:18px 0 0}
    .auth-foot a{color:var(--ss-primary);text-decoration:none;font-weight:600}
  `]
})
export class ForgotPasswordComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly cdr = inject(ChangeDetectorRef);

  step: 1 | 2 | 3 = 1;
  email = '';
  otp = '';
  resetToken = '';
  newPassword = '';
  loading = false;
  error = '';
  message = '';

  sendOtp(): void {
    this.loading = true;
    this.error = '';
    this.auth.forgotPassword(this.email.trim()).subscribe({
      next: (res) => {
        this.loading = false;
        this.message = res.message;
        this.step = 2;
        this.cdr.markForCheck();
      },
      error: (err: HttpErrorResponse) => {
        this.loading = false;
        this.error = err.error?.detail || 'Could not send verification code.';
        this.cdr.markForCheck();
      }
    });
  }

  confirmOtp(): void {
    this.loading = true;
    this.error = '';
    this.auth.verifyOtp(this.email.trim(), this.otp.trim()).subscribe({
      next: (res) => {
        this.loading = false;
        this.resetToken = res.resetToken;
        this.message = 'Code verified. Choose a new password.';
        this.step = 3;
        this.cdr.markForCheck();
      },
      error: (err: HttpErrorResponse) => {
        this.loading = false;
        this.error = err.error?.detail || 'Invalid or expired verification code.';
        this.cdr.markForCheck();
      }
    });
  }

  submitReset(): void {
    this.loading = true;
    this.error = '';
    this.auth.resetPassword(this.email.trim(), this.resetToken, this.newPassword).subscribe({
      next: (res) => {
        this.loading = false;
        this.auth.setNotice(res.message);
        this.router.navigate(['/login']);
      },
      error: (err: HttpErrorResponse) => {
        this.loading = false;
        const fieldErrors = err.error?.errors ? Object.values(err.error.errors).join(' ') : '';
        this.error = fieldErrors || err.error?.detail || 'Could not reset password.';
        this.cdr.markForCheck();
      }
    });
  }
}
