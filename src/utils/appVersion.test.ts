import test from 'node:test';
import assert from 'node:assert/strict';
import { resolveActiveAppBuild } from './appVersion';

test('resolveActiveAppBuild keeps baked build version when localStorage is empty or stale', () => {
  assert.deepEqual(resolveActiveAppBuild(null, null, '1.4.0', 200), {
    version: '1.4.0',
    buildCode: 200,
  });

  // Stale 1.3.99 cached in localStorage should update to baked 1.4.0 (200)
  assert.deepEqual(resolveActiveAppBuild('1.3.99', 199, '1.4.0', 200), {
    version: '1.4.0',
    buildCode: 200,
  });

  // Stale legacy build code 140 for 1.4.0 updates to 200
  assert.deepEqual(resolveActiveAppBuild('1.4.0', 140, '1.4.0', 200), {
    version: '1.4.0',
    buildCode: 200,
  });
});

test('resolveActiveAppBuild preserves newer GitHub release version pulled after build', () => {
  assert.deepEqual(resolveActiveAppBuild('1.4.5', 205, '1.4.0', 200), {
    version: '1.4.5',
    buildCode: 205,
  });
});
