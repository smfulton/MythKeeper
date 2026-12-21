import type { CampaignRole } from "../../types/campaign";

export interface MemberAnswer {
    username: string;
    displayName: string;
    role: CampaignRole;
    /** Null: never accepted. Lower than the version: accepted an older one. */
    acceptedVersion: number | null;
    acceptedAt: string | null;
}

export interface SessionZero {
    tone: string | null;
    houseRules: string | null;
    expectations: string | null;
    /** 0 while nothing is written. */
    version: number;
    updatedAt: string | null;
    updatedBy: string | null;
    myAcceptedVersion: number | null;
    myAcceptedAt: string | null;
    /** Everyone's answers, for GMs only; null for players. */
    members: MemberAnswer[] | null;
}

export interface SessionZeroRequest {
    tone: string;
    houseRules: string;
    expectations: string;
    /** The version that was read; 0 when nothing was written. */
    version: number;
    /** Ask the table to accept it again (default true). */
    askAgain?: boolean;
}
