import { passwordProblem } from './passwordPolicy';

it('accepts 12 characters and rejects 11', () => {
  expect(passwordProblem('a'.repeat(12))).toBeNull();
  expect(passwordProblem('a'.repeat(11))).toBe('Minimal 12 karakter');
});

it('counts the 72 byte limit in UTF-8 bytes, like BCrypt', () => {
  expect(passwordProblem('a'.repeat(72))).toBeNull();
  expect(passwordProblem('a'.repeat(73))).toMatch(/72 byte/);
  // 36 two-byte characters are 72 bytes; one more crosses the limit although only 37 characters long.
  expect(passwordProblem('é'.repeat(36))).toBeNull();
  expect(passwordProblem('é'.repeat(37))).toMatch(/72 byte/);
});
