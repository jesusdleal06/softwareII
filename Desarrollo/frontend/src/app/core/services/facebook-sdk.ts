import { DOCUMENT } from '@angular/common';
import { inject, Injectable } from '@angular/core';

/** Options of `FB.init` that the embedded signup needs. */
export interface FacebookSdkInitOptions {
  appId: string;
  version: string;
  xfbml: boolean;
  cookie: boolean;
}

/** Options of `FB.login` for Embedded Signup v4 (spec §4). */
export interface FacebookSdkLoginOptions {
  config_id: string;
  response_type: 'code';
  override_default_response_type: boolean;
  extras: { version: 'v4'; setup: Record<string, never> };
}

export interface FacebookLoginResponse {
  authResponse?: { code?: string };
  status?: string;
}

/** The slice of the Facebook JavaScript SDK that this feature uses. */
export interface FacebookSdk {
  init(options: FacebookSdkInitOptions): void;
  login(
    options: FacebookSdkLoginOptions,
    callback: (response: FacebookLoginResponse) => void,
  ): void;
}

const SDK_URL = 'https://connect.facebook.net/en_US/sdk.js';

type FacebookWindow = Window & { FB?: FacebookSdk };

/**
 * Loads the Facebook SDK on demand instead of at application startup (spec §6.1).
 * It is an injectable seam: unit tests replace it with a fake and the end to end
 * test intercepts the script and defines `window.FB` itself.
 */
@Injectable({ providedIn: 'root' })
export class FacebookSdkLoader {
  private readonly document = inject(DOCUMENT);
  private pending: Promise<FacebookSdk> | null = null;

  load(): Promise<FacebookSdk> {
    const existing = this.existingSdk();
    if (existing) return Promise.resolve(existing);

    this.pending ??= this.injectScript();
    return this.pending;
  }

  private existingSdk(): FacebookSdk | null {
    const view = this.document.defaultView as FacebookWindow | null;
    return view?.FB ?? null;
  }

  private injectScript(): Promise<FacebookSdk> {
    return new Promise<FacebookSdk>((resolve, reject) => {
      const script = this.document.createElement('script');
      script.src = SDK_URL;
      script.async = true;
      script.defer = true;
      script.onload = () => {
        const sdk = this.existingSdk();
        if (sdk) {
          resolve(sdk);
        } else {
          reject(new Error('El SDK de Meta no se inicializó.'));
        }
      };
      script.onerror = () => {
        script.remove();
        reject(new Error('No pudimos cargar el SDK de Meta.'));
      };
      this.document.head.appendChild(script);
    }).catch((error: unknown) => {
      this.pending = null;
      throw error;
    });
  }
}
