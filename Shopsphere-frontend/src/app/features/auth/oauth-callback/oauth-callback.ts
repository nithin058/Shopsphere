import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { CartStateService } from '../../../core/services/cart-state.service';

@Component({
  selector: 'app-oauth-callback',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div style="min-height:60vh;display:flex;align-items:center;justify-content:center;font-size:15px;color:#475569">
      Completing sign-in...
    </div>
  `
})
export class OAuthCallbackComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly cartState = inject(CartStateService);
  private readonly router = inject(Router);

  ngOnInit(): void {
    const hash = typeof window !== 'undefined' ? window.location.hash.replace(/^#/, '') : '';
    const params = new URLSearchParams(hash);

    // Immediately scrub token fragment from the browser address bar/history
    if (typeof window !== 'undefined') {
      window.history.replaceState(null, '', window.location.pathname);
    }

    const error = params.get('error');
    if (error) {
      this.auth.setNotice(error);
      this.router.navigate(['/login']);
      return;
    }

    const accessToken = params.get('access_token');
    const refreshToken = params.get('refresh_token');
    if (!accessToken || !refreshToken) {
      this.auth.setNotice('Google sign-in did not return valid tokens.');
      this.router.navigate(['/login']);
      return;
    }

    this.auth.setTokensFromOAuthCallback(accessToken, refreshToken);
    this.auth.fetchMe().subscribe({
      next: (user) => {
        if (user.role === 'CUSTOMER') {
          this.cartState.refresh();
        }
        this.router.navigateByUrl(this.auth.defaultRouteForRole(user.role));
      },
      error: () => {
        this.auth.clearSession();
        this.auth.setNotice('Could not load your account after Google sign-in.');
        this.router.navigate(['/login']);
      }
    });
  }
}
