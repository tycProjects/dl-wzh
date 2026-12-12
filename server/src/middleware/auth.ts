import { Request, Response, NextFunction } from 'express';
import { AdminRole, VerifiedUser, verifyBearerToken } from '../services/firebaseAdmin';

export interface AuthenticatedRequest extends Request {
  user?: VerifiedUser;
}

export async function requireAuth(req: AuthenticatedRequest, res: Response, next: NextFunction): Promise<void> {
  const authHeader = req.headers.authorization || '';
  const token = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
  if (!token) {
    res.status(401).json({ error: 'Authorization Bearer token required' });
    return;
  }
  try {
    req.user = await verifyBearerToken(token);
    next();
  } catch (err) {
    res.status(401).json({ error: 'Invalid or expired Firebase ID token', details: err instanceof Error ? err.message : String(err) });
  }
}

export function requireAdmin(minRole: AdminRole = 'moderator') {
  const hierarchy: Record<AdminRole, number> = {
    moderator: 1,
    admin: 2,
    owner: 3
  };
  return (req: AuthenticatedRequest, res: Response, next: NextFunction): void => {
    const user = req.user;
    if (!user || !user.adminRole) {
      res.status(403).json({ error: 'Admin access denied' });
      return;
    }
    if (hierarchy[user.adminRole] < hierarchy[minRole]) {
      res.status(403).json({ error: `Role '${minRole}' or higher required` });
      return;
    }
    next();
  };
}
