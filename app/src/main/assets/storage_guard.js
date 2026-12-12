/* REVOX STUDIOS V12.1 compatible module. */
/* Included in REVOX STUDIOS V12.0 release bundle. */
/* REVOX STUDIOS V11.3 — resilient local-storage schema guard. */
(function (root) {
  'use strict';
  function clone(value) {
    if (value === undefined) return undefined;
    try { return JSON.parse(JSON.stringify(value)); }
    catch (_) { return Array.isArray(value) ? [] : (value && typeof value === 'object' ? {} : value); }
  }
  function normalize(key, value, fallback) {
    if (Array.isArray(fallback)) {
      if (!Array.isArray(value)) return clone(fallback);
      // Remove null/primitive records that otherwise break renderers using .map/.filter.
      if (key === 'secrets') return value.filter(item => typeof item === 'string').slice(0, 200);
      return value.filter(item => item !== null && typeof item === 'object' && !Array.isArray(item)).slice(0, 1000);
    }
    if (fallback !== null && typeof fallback === 'object') {
      return value !== null && typeof value === 'object' && !Array.isArray(value) ? value : clone(fallback);
    }
    if (fallback !== undefined && typeof value !== typeof fallback) return clone(fallback);
    return value;
  }
  const api = Object.freeze({ normalize, clone });
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  root.NexusStorageGuard = api;
})(typeof window !== 'undefined' ? window : globalThis);
