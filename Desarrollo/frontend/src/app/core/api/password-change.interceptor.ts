import { DOCUMENT } from '@angular/common';
import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { tap } from 'rxjs';
import { ClinicApi } from './clinic-api';
import { toApiError } from './api-error';
import { PASSWORD_CHANGE_REQUIRED, PasswordChangeGate } from './password-change';

export const passwordChangeInterceptor: HttpInterceptorFn = (request, next) => {
  const authorization = request.headers.get('Authorization');
  if (!authorization?.startsWith('Bearer ')) return next(request);
  const document = inject(DOCUMENT);
  const url = new URL(request.url, document.baseURI);
  if (url.origin !== document.location.origin || !url.pathname.startsWith('/api/v1/')) {
    return next(request);
  }
  const gate = inject(PasswordChangeGate);
  const api = inject(ClinicApi);
  const version = gate.version;
  return next(request).pipe(tap({
    error: (error: unknown) => {
      const failure = toApiError(error);
      if (failure.status === 401) {
        api.rejectBearer(authorization, failure.code === 'clinic_inactive' ? 'clinic' : 'session');
      } else if (gate.version === version && failure.status === 403 && failure.code === PASSWORD_CHANGE_REQUIRED) {
        gate.require();
      }
    },
  }));
};
