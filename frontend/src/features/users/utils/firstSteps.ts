import { sectionPath } from "../../campaign/utils/campaignPaths";
import type { FirstSteps, StepKind } from "../services/firstStepsApi";

export interface StepText {
    title: string;
    text: string;
    /** On the button. */
    action: string;
    to: (campaign: { id: string; name: string }) => string;
}

export const STEP_TEXTS: Record<StepKind, StepText> = {
    CREATE_CAMPAIGN: { title: "Create a campaign", text: "", action: "Create", to: () => "/campaigns#new" },
    INVITE_PLAYERS: {
        title: "Invite your players",
        text: "Make an invite and send its link. They can sign up on the way.",
        action: "Invite players",
        to: campaign => sectionPath(campaign, "members")
    },
    ADD_MAP: {
        title: "Add a map",
        text: "Any picture works: a battle map, a region, a sketch.",
        action: "Upload a map",
        to: campaign => sectionPath(campaign, "maps")
    },
    RUN_SESSION: {
        title: "Start a live session and roll",
        text: "Press Start session, then type /roll 1d20 in the chat. Trying it alone is fine.",
        action: "Open the live table",
        to: campaign => sectionPath(campaign, "live")
    },
    JOIN_CAMPAIGN: { title: "Join a campaign", text: "", action: "Join", to: () => "/campaigns" },
    SESSION_ZERO: {
        title: "Read session zero",
        text: "What your table agrees on before you play.",
        action: "Read it",
        to: campaign => sectionPath(campaign, "session-zero")
    },
    GET_CHARACTER: {
        title: "Get your character",
        text: "Claim one your GM made, or add your own if your GM allows it.",
        action: "See characters",
        to: campaign => sectionPath(campaign, "characters")
    },
    PICK_DICE: {
        title: "Pick your dice",
        text: "The color and look everyone sees when you roll.",
        action: "Pick dice",
        to: () => "/settings#dice"
    },
    ROLL_DICE: {
        title: "Roll a die",
        text: "Once your GM starts a session, type /roll 1d20 in its chat.",
        action: "Open the live table",
        to: campaign => sectionPath(campaign, "live")
    }
};

/** The first one that isn't done gets the button; null when all are. */
export const nextStep = ({ steps }: FirstSteps): StepKind | null => steps.find(step => !step.done)?.kind ?? null;

export const isFinished = (first: FirstSteps): boolean => first.steps.length > 0 && nextStep(first) === null;
