import { DOCUMENT } from '@angular/common';
import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { tap } from 'rxjs';
import { toApiError } from './api-error';
import { PASSWORD_CHANGE_REQUIRED, PasswordChangeGate } from './password-change';

export const passwordChangeInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.headers.get('Authorization')?.startsWith('Bearer ')) return next(request);
  const document = inject(DOCUMENT);
  const url = new URL(request.url, document.baseURI);
  if (url.origin !== document.location.origin || !url.pathname.startsWith('/api/v1/')) {
    return next(request);
  }
  const gate = inject(PasswordChangeGate);
  const version = gate.version;
  return next(request).pipe(tap({
    error: (error: unknown) => {
      const failure = toApiError(error);
      if (gate.version === version && failure.status === 403 && failure.code === PASSWORD_CHANGE_REQUIRED) {
        gate.require();
      }
    },
  }));
};
