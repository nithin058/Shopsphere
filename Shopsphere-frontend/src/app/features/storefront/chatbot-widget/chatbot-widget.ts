import { Component, inject, signal, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { environment } from '../../../../environments/environment';
import { optimizeCloudinaryUrl } from '../../../shared/utils/cloudinary-url';
import { formatInr } from '../../../shared/utils/status-badge';

interface SuggestedProduct {
  id: number;
  name: string;
  categoryName: string;
  vendorName: string;
  price: number;
  availableQuantity: number;
  imageUrl: string | null;
}

interface ChatResponse {
  sessionId: string;
  reply: string;
  providerMode: string;
  suggestedProducts: SuggestedProduct[];
  timestamp: string;
}

interface UiMessage {
  role: 'user' | 'assistant';
  content: string;
  mode?: string;
  products?: SuggestedProduct[];
}

@Component({
  selector: 'app-chatbot-widget',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="cb-root">
      @if (open()) {
        <section class="cb-panel ss-card">
          <header class="cb-head">
            <div>
              <strong>ShopSphere Assistant</strong>
              <small>{{ lastMode() === 'GEMINI' ? 'Powered by Gemini AI' : 'Live Catalog Assistant' }}</small>
            </div>
            <button type="button" class="cb-close" (click)="open.set(false)" aria-label="Close chat">×</button>
          </header>

          <div class="cb-body">
            @for (m of messages; track $index) {
              <div class="cb-msg" [class.cb-user]="m.role === 'user'">
                <div class="cb-bubble">{{ m.content }}</div>
                @if (m.products && m.products.length > 0) {
                  <div class="cb-prods">
                    @for (p of m.products; track p.id) {
                      <a [routerLink]="['/products', p.id]" class="cb-prod" (click)="open.set(false)">
                        @if (p.imageUrl) {
                          <img [src]="optImg(p.imageUrl)" [alt]="p.name" width="42" height="42" loading="lazy" />
                        }
                        <div>
                          <strong>{{ p.name }}</strong>
                          <span>{{ formatInr(p.price) }} · {{ p.availableQuantity > 0 ? p.availableQuantity + ' left' : 'Out' }}</span>
                        </div>
                      </a>
                    }
                  </div>
                }
              </div>
            }
            @if (sending) {
              <div class="cb-msg"><div class="cb-bubble cb-typing">Thinking...</div></div>
            }
          </div>

          <div class="cb-prompts">
            @for (q of quickPrompts; track q) {
              <button type="button" (click)="sendQuick(q)">{{ q }}</button>
            }
          </div>

          <form class="cb-input-row" (ngSubmit)="send()">
            <input
              type="text"
              name="msg"
              class="ss-input"
              [(ngModel)]="draft"
              placeholder="Ask about products, prices, stock..."
              [disabled]="sending"
            />
            <button type="submit" class="ss-btn ss-btn-primary ss-btn-sm" [disabled]="sending || !draft.trim()">Send</button>
          </form>
        </section>
      }

      <button type="button" class="cb-fab" (click)="open.set(!open())" [attr.aria-label]="open() ? 'Close assistant' : 'Open AI assistant'">
        @if (open()) { × } @else {
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M21 15a2 2 0 01-2 2H7l-4 4V5a2 2 0 012-2h14a2 2 0 012 2z"/>
          </svg>
        }
      </button>
    </div>
  `,
  styles: [`
    .cb-root{position:fixed;bottom:20px;right:20px;z-index:80;display:flex;flex-direction:column;align-items:flex-end;gap:12px}
    .cb-fab{width:54px;height:54px;border-radius:50%;border:0;background:var(--ss-primary);color:#fff;font-size:26px;display:inline-flex;align-items:center;justify-content:center;cursor:pointer;box-shadow:var(--ss-shadow-lg)}
    .cb-panel{width:350px;max-width:calc(100vw - 28px);height:480px;max-height:76vh;display:flex;flex-direction:column;overflow:hidden;box-shadow:var(--ss-shadow-lg)}
    .cb-head{display:flex;align-items:center;justify-content:space-between;padding:12px 16px;background:#0f172a;color:#fff}
    .cb-head strong{display:block;font-size:14px}
    .cb-head small{display:block;font-size:11px;color:#94a3b8}
    .cb-close{background:none;border:0;color:#fff;font-size:22px;cursor:pointer;line-height:1}
    .cb-body{flex:1;overflow-y:auto;padding:12px;display:flex;flex-direction:column;gap:10px;background:#f8fafc}
    .cb-msg{display:flex;flex-direction:column;align-items:flex-start;gap:6px}
    .cb-user{align-items:flex-end}
    .cb-bubble{max-width:88%;padding:9px 12px;border-radius:12px;font-size:13px;line-height:1.45;white-space:pre-line;background:#fff;border:1px solid var(--ss-border);color:var(--ss-text)}
    .cb-user .cb-bubble{background:var(--ss-primary);color:#fff;border-color:var(--ss-primary)}
    .cb-typing{color:var(--ss-text-muted);font-style:italic}
    .cb-prods{display:flex;flex-direction:column;gap:6px;width:92%}
    .cb-prod{display:flex;align-items:center;gap:8px;padding:6px 8px;background:#fff;border:1px solid var(--ss-border);border-radius:8px;text-decoration:none;color:var(--ss-text)}
    .cb-prod img{width:38px;height:38px;object-fit:contain;border-radius:6px;background:#fff}
    .cb-prod strong{display:block;font-size:12px}
    .cb-prod span{display:block;font-size:11px;color:var(--ss-text-muted)}
    .cb-prompts{display:flex;gap:6px;overflow-x:auto;padding:8px 10px;border-top:1px solid var(--ss-border);background:#fff}
    .cb-prompts button{white-space:nowrap;font-size:11px;padding:4px 9px;border-radius:999px;border:1px solid var(--ss-border-strong);background:#f8fafc;color:var(--ss-text-body);cursor:pointer}
    .cb-input-row{display:flex;gap:6px;padding:10px;border-top:1px solid var(--ss-border);background:#fff}
    .cb-input-row input{flex:1;padding:7px 10px;font-size:13px}
  `]
})
export class ChatbotWidgetComponent {
  private readonly http = inject(HttpClient);
  private readonly cdr = inject(ChangeDetectorRef);

  readonly open = signal(false);
  readonly lastMode = signal('LOCAL_CATALOG_FALLBACK');
  readonly quickPrompts = ['Compare laptops', 'Products under 5000', 'Categories', 'My orders', 'Out of stock'];
  readonly formatInr = formatInr;

  sessionId = '';
  draft = '';
  sending = false;
  messages: UiMessage[] = [
    { role: 'assistant', content: 'Hi! I am the ShopSphere Shopping Assistant. Ask me to find products, compare items, check stock, or review your recent orders.' }
  ];

  sendQuick(text: string): void {
    this.draft = text;
    this.send();
  }

  send(): void {
    const text = this.draft.trim();
    if (!text || this.sending) return;
    this.draft = '';
    this.messages = [...this.messages, { role: 'user', content: text }];
    this.sending = true;
    this.cdr.markForCheck();

    this.http.post<ChatResponse>(`${environment.apiUrl}/chat`, {
      sessionId: this.sessionId || null,
      message: text,
      userId: 1
    }).subscribe({
      next: (res) => {
        this.sessionId = res.sessionId;
        this.lastMode.set(res.providerMode);
        this.messages = [...this.messages, {
          role: 'assistant',
          content: res.reply,
          mode: res.providerMode,
          products: res.suggestedProducts
        }];
        this.sending = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.messages = [...this.messages, {
          role: 'assistant',
          content: 'Sorry, the assistant is temporarily unavailable. Please try again in a moment.'
        }];
        this.sending = false;
        this.cdr.markForCheck();
      }
    });
  }

  optImg(url: string): string {
    return optimizeCloudinaryUrl(url, 90, 90);
  }
}
