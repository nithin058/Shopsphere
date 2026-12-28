import { ChangeDetectorRef, Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../../core/auth/auth.service';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="auth-wrap">
      <div class="auth-card">
        <div class="auth-head">
          <a routerLink="/" class="auth-brand">ShopSphere</a>
          <h1>Create your account</h1>
          <div class="tab-row">
            <button type="button" [class.active]="mode === 'CUSTOMER'" (click)="mode = 'CUSTOMER'; error = ''">Customer</button>
            <button type="button" [class.active]="mode === 'VENDOR'" (click)="mode = 'VENDOR'; error = ''">Vendor</button>
          </div>
        </div>

        @if (error) {
          <div class="auth-alert err">{{ error }}</div>
        }
        @if (success) {
          <div class="auth-alert ok">{{ success }}</div>
        }

        <form (ngSubmit)="submit()" #f="ngForm" class="auth-form">
          <label>Full name <input type="text" name="fullName" [(ngModel)]="fullName" required maxlength="100" class="ss-input" /></label>
          <label>Email address <input type="email" name="email" [(ngModel)]="email" required maxlength="150" class="ss-input" /></label>
          <label>
            Password
            <input type="password" name="password" [(ngModel)]="password" required minlength="8" maxlength="72" class="ss-input" />
            <small class="hint">8–72 chars with uppercase, lowercase, digit, and special character.</small>
          </label>

          @if (mode === 'VENDOR') {
            <label>Business name <input type="text" name="businessName" [(ngModel)]="businessName" required maxlength="150" class="ss-input" /></label>
            <label>Phone number <input type="tel" name="phone" [(ngModel)]="phone" required placeholder="9876543210" class="ss-input" /></label>
            <label>Description <input type="text" name="description" [(ngModel)]="description" maxlength="500" class="ss-input" /></label>
          }

          <button type="submit" class="ss-btn ss-btn-primary auth-submit" [disabled]="loading || f.invalid">
            {{ loading ? 'Creating account...' : (mode === 'VENDOR' ? 'Register as Vendor' : 'Create Account') }}
          </button>
        </form>

        <p class="auth-foot">Already have an account? <a routerLink="/login">Sign in</a></p>
      </div>
    </div>
  `,
  styles: [`
    .auth-wrap{min-height:calc(100vh - 140px);display:flex;align-items:center;justify-content:center;padding:32px 16px}
    .auth-card{width:100%;max-width:440px;background:#fff;border:1px solid var(--ss-border);border-radius:14px;padding:28px;box-shadow:var(--ss-shadow-sm)}
    .auth-head{text-align:center;margin-bottom:18px}
    .auth-brand{display:inline-block;font-weight:800;font-size:20px;color:var(--ss-primary);text-decoration:none;margin-bottom:6px}
    .auth-head h1{font-size:22px;margin:0 0 12px}
    .tab-row{display:flex;gap:6px;background:#f1f5f9;padding:4px;border-radius:10px}
    .tab-row button{flex:1;border:0;background:transparent;padding:8px;border-radius:8px;font-weight:600;font-size:13px;cursor:pointer;color:var(--ss-text-muted)}
    .tab-row button.active{background:#fff;color:var(--ss-primary);box-shadow:0 1px 2px rgba(0,0,0,.08)}
    .auth-form{display:flex;flex-direction:column;gap:12px}
    .auth-form label{display:flex;flex-direction:column;gap:5px;font-size:13px;font-weight:600;color:var(--ss-text-body)}
    .hint{font-weight:400;font-size:11px;color:var(--ss-text-muted)}
    .auth-submit{width:100%;justify-content:center;padding:10px 16px;margin-top:4px}
    .auth-alert{padding:10px 12px;border-radius:8px;font-size:13px;margin-bottom:12px}
    .auth-alert.err{background:#fef2f2;color:#b91c1c;border:1px solid #fecaca}
    .auth-alert.ok{background:#ecfdf5;color:#047857;border:1px solid #a7f3d0}
    .auth-foot{text-align:center;font-size:13px;color:var(--ss-text-muted);margin:16px 0 0}
    .auth-foot a{color:var(--ss-primary);text-decoration:none;font-weight:600}
  `]
})
export class RegisterComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly cdr = inject(ChangeDetectorRef);

  mode: 'CUSTOMER' | 'VENDOR' = 'CUSTOMER';
  fullName = '';
  email = '';
  password = '';
  businessName = '';
  phone = '';
  description = '';
  loading = false;
  error = '';
  success = '';

  submit(): void {
    if (this.loading) return;
    this.error = '';
    this.success = '';
    this.loading = true;

    const obs = this.mode === 'VENDOR'
      ? this.auth.registerVendor({
          fullName: this.fullName.trim(),
          email: this.email.trim(),
          password: this.password,
          businessName: this.businessName.trim(),
          phone: this.phone.trim(),
          description: this.description.trim() || undefined
        })
      : this.auth.registerCustomer({
          fullName: this.fullName.trim(),
          email: this.email.trim(),
          password: this.password
        });

    obs.subscribe({
      next: () => {
        this.loading = false;
        this.auth.setNotice('Account created! Please sign in with your new credentials.');
        this.router.navigate(['/login']);
      },
      error: (err: HttpErrorResponse) => {
        this.loading = false;
        const fieldErrors = err.error?.errors ? Object.values(err.error.errors).join(' ') : '';
        this.error = fieldErrors || err.error?.detail || 'Registration failed. Please check your details.';
        this.cdr.markForCheck();
      }
    });
  }
}
