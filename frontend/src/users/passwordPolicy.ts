// Same limits as the server's PasswordPolicy: BCrypt reads only 72 bytes, so the cap is in UTF-8 bytes, not characters.
export function passwordProblem(password: string): string | null {
  // UTF-16 units, as Java String.length() counts them.
  if (password.length < 12) return 'Minimal 12 karakter';
  if (new TextEncoder().encode(password).length > 72) return 'Maksimal 72 byte (huruf beraksen dihitung lebih dari 1)';
  return null;
}
