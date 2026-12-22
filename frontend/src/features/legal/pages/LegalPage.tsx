import { type ReactNode, useEffect, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { ArrowLeft, Shield } from "lucide-react";

import ThemeToggle from "../../../components/ThemeToggle";
import { getLegalInfo, type LegalInfo } from "../services/legalApi";

/** When the text below last changed in substance. Change it with the text. */
const LEGAL_UPDATED = "21 December 2026";

const SECTIONS = [
    ["terms", "Terms of use"],
    ["privacy", "Privacy policy"],
    ["cookies", "Cookies and browser storage"],
    ["credits", "Credits and trademarks"]
] as const;

/** A detail the operator hasn't set, shown as missing rather than made up. */
function Given({ value, missing }: { value: string | null | undefined; missing: string }) {
    return value
        ? <strong className="font-medium text-zinc-800 dark:text-zinc-200">{value}</strong>
        : <span className="rounded bg-amber-100 px-1 text-amber-800 dark:bg-amber-900/40 dark:text-amber-300">{missing}</span>;
}

function Section({ id, title, children }: { id: string; title: string; children: ReactNode }) {
    return (
        <section id={id} aria-labelledby={`${id}-title`} className="scroll-mt-6 space-y-3">
            <h2 id={`${id}-title`} className="text-xl font-semibold text-zinc-900 dark:text-zinc-100">{title}</h2>
            {children}
        </section>
    );
}

function Heading({ children }: { children: ReactNode }) {
    return <h3 className="pt-2 font-medium text-zinc-900 dark:text-zinc-100">{children}</h3>;
}

/**
 * The terms, privacy policy, cookie notice and credits, on one page that anyone can read, signed in or not. Who
 * runs the site, a contact and whose law applies come from the server's settings (app.legal.*).
 */
export default function LegalPage() {
    const { hash } = useLocation();
    const [info, setInfo] = useState<LegalInfo | null>(null);
    const [failed, setFailed] = useState(false);

    useEffect(() => {
        let cancelled = false;
        getLegalInfo()
            .then(data => !cancelled && setInfo(data))
            .catch(() => !cancelled && setFailed(true));
        return () => {
            cancelled = true;
        };
    }, []);

    // The page fills in after loading, so a link to a section scrolls once it's there.
    useEffect(() => {
        if (hash && (info || failed)) {
            document.getElementById(hash.slice(1))?.scrollIntoView();
        }
    }, [hash, info, failed]);

    const operator = <Given value={info?.operator} missing="the operator (not given yet)" />;
    const contact = info?.contact
        ? (/^[^\s@]+@[^\s@]+$/.test(info.contact)
            ? <a href={`mailto:${info.contact}`} className="text-indigo-600 hover:underline dark:text-indigo-400">{info.contact}</a>
            : <Given value={info.contact} missing="" />)
        : <Given value={null} missing="a contact (not given yet)" />;

    return (
        <div className="min-h-screen bg-zinc-100 px-4 py-8 text-zinc-700 dark:bg-zinc-950 dark:text-zinc-300">
            <div className="fixed right-6 top-6">
                <ThemeToggle />
            </div>
            <article className="mx-auto max-w-3xl space-y-8 rounded-2xl border border-zinc-200 bg-white p-6 text-sm leading-relaxed shadow-sm sm:p-10 dark:border-zinc-800 dark:bg-zinc-900">
                <header className="space-y-3">
                    <Link to="/" className="flex items-center gap-1 text-indigo-600 hover:text-indigo-500 dark:text-indigo-400">
                        <ArrowLeft size={14} aria-hidden="true" />
                        MythKeeper
                    </Link>
                    <div className="flex items-center gap-3">
                        <span className="flex h-10 w-10 items-center justify-center rounded-lg bg-indigo-600 text-white">
                            <Shield size={20} aria-hidden="true" />
                        </span>
                        <h1 className="text-3xl font-bold text-zinc-900 dark:text-zinc-100">Terms, privacy and credits</h1>
                    </div>
                    <p className="text-zinc-500">Last updated {LEGAL_UPDATED}.</p>
                    {failed && (
                        <p role="alert" className="text-red-500">
                            Couldn&apos;t load who runs this site. The text below still applies.
                        </p>
                    )}
                    <nav aria-label="On this page" className="flex flex-wrap gap-x-4 gap-y-1">
                        {SECTIONS.map(([id, title]) => (
                            <a key={id} href={`#${id}`} className="text-indigo-600 hover:underline dark:text-indigo-400">{title}</a>
                        ))}
                    </nav>
                    <p>
                        This MythKeeper site is run by {operator}. Questions, requests about your data and reports of misuse
                        go to {contact}. MythKeeper is software for running tabletop roleplaying campaigns: notes, maps,
                        character sheets, live sessions and the like.
                    </p>
                </header>

                <Section id="terms" title="Terms of use">
                    <p>By creating an account or using this site you agree to these terms. If you don&apos;t, please don&apos;t use it.</p>

                    <Heading>Your account</Heading>
                    <p>
                        You need to be at least 13, or older where the law of your country says so (16 in some European
                        countries), to make an account. Keep your password to yourself; you are responsible for what is done
                        with your account. One account per person.
                    </p>

                    <Heading>What you put here</Heading>
                    <p>
                        What you write and upload stays yours. You let the operator store it, copy it as needed to keep the
                        site running and backed up, and show it to the people you share it with, and for nothing else. Who in
                        a campaign sees what follows the campaign&apos;s roles and what you choose to share; a campaign&apos;s
                        game masters can see and change its content.
                    </p>
                    <p>Don&apos;t upload or post:</p>
                    <ul className="list-disc space-y-1 pl-6">
                        <li>material you have no right to share, such as copies of published rulebooks, adventures or art you don&apos;t own;</li>
                        <li>anything illegal, or that harasses, threatens or exposes other people;</li>
                        <li>malware, or anything meant to break the site or get around its limits and permissions.</li>
                    </ul>
                    <p>
                        The operator may remove content, or suspend or close accounts, that break these terms. A campaign&apos;s
                        game masters decide who plays in it.
                    </p>

                    <Heading>Games and their publishers</Heading>
                    <p>
                        Game systems belong to their publishers. The sheet presets here are made for this site and contain no
                        rulebook text. A character sheet PDF you import is read on your own device; only the values you choose
                        are saved.
                    </p>

                    <Heading>No guarantees</Heading>
                    <p>
                        The site is provided as it is, without any warranty. It may change, be unavailable or lose data, so
                        keep your own copy of anything important (a campaign can be printed or backed up). As far as the law
                        allows, the operator isn&apos;t liable for losses that come from using the site.
                    </p>

                    <Heading>Changes, and the law that applies</Heading>
                    <p>
                        These terms can change; the date at the top says when they last did, and using the site after a change
                        means accepting it. They are governed by the law of <Given value={info?.jurisdiction} missing="the operator's country (not given yet)" />,
                        except where the law of your own country protects you more.
                    </p>
                </Section>

                <Section id="privacy" title="Privacy policy">
                    <p>
                        The operator, {operator}, decides what happens to the data on this site and is the one to ask
                        about it. In short: only what the site needs to work is kept, it is shown only to the people it is
                        meant for, and nothing is sold, used for advertising or tracked across other sites.
                    </p>

                    <Heading>What is kept, and why</Heading>
                    <ul className="list-disc space-y-1 pl-6">
                        <li><strong>Your account:</strong> username, display name and email address, and your password stored only as a one-way hash that can&apos;t be turned back into it. To sign you in and to reach you.</li>
                        <li><strong>What you make:</strong> campaigns, notes, characters and sheets, maps, tokens and drawings, pictures and handouts you upload, chat messages and dice rolls, schedules and answers, journals, loot. To run your games. Lines and veils are stored without saying who added them.</li>
                        <li><strong>Settings and notifications:</strong> what you chose to be told about, and the notices themselves.</li>
                        <li><strong>Signing in:</strong> a record of each signed-in device (a scrambled token, the kind of browser and system, such as &ldquo;Firefox on Windows&rdquo;, when you signed in and when it was last used), so you stay signed in for up to 30 days. Failed sign-ins keep the username tried and the network (IP) address it came from for one day, to slow down password guessing. Codes for resetting a password or confirming an email address are kept until they are used, or for about a day, with the new address if you are changing yours.</li>
                        <li><strong>Errors:</strong> when something breaks on the server or in the page, which kind of error it was, where in the program and when, for 30 days. Not who it happened to. The server&apos;s own log can say more about an error.</li>
                    </ul>
                    <p>
                        The legal basis is providing the service you signed up for, and, for the sign-in records, keeping
                        accounts safe.
                    </p>

                    <Heading>What is not collected</Heading>
                    <p>
                        No advertising, no analytics, no tracking pixels, no third-party scripts. A character sheet PDF you
                        import is read in your browser and never uploaded.
                    </p>

                    <Heading>Who else sees it</Heading>
                    <ul className="list-disc space-y-1 pl-6">
                        <li>The members of each campaign, as its roles allow.</li>
                        <li>The operator, who runs the server and its database.</li>
                        <li>The company that hosts the server, which stores the data for the operator.</li>
                        <li>If email is turned on, the mail service that delivers it receives your address and the message.</li>
                        <li>Anyone the law requires the operator to tell.</li>
                    </ul>

                    <Heading>How long</Heading>
                    <p>
                        As long as your account exists. Deleted notes, characters, quests, places and sessions can be brought
                        back for 30 days and are then removed for good.
                    </p>
                    <p>
                        You can delete your account in Settings. That removes your sign-in, email address, notifications,
                        private notes, journals, and the campaigns that only you are in. What you wrote for other
                        people&apos;s campaigns stays there without your name, and your characters stay for someone else to
                        play. Your name can remain where someone typed it, or in the log of a campaign you had already left;
                        ask {contact} to have that removed.
                    </p>

                    <Heading>Your rights</Heading>
                    <p>
                        You can download your data and delete your account in Settings. You can also ask to see, correct,
                        delete or take a copy of your data, and object to how it is used, by writing to {contact}. Where data-protection law such as the GDPR applies, you can also complain to your
                        data-protection authority.
                    </p>
                </Section>

                <Section id="cookies" title="Cookies and browser storage">
                    <p>
                        This site sets one cookie, <code className="rounded bg-zinc-100 px-1 dark:bg-zinc-800">mk_refresh</code>.
                        It keeps you signed in for up to 30 days, can&apos;t be read by scripts on the page, is sent only to
                        this site, and is removed when you sign out. It is strictly necessary for signing in, so the site
                        doesn&apos;t ask for consent to it, and there is no consent banner.
                    </p>
                    <p>
                        Your browser also keeps a few things in its own storage: your short-lived sign-in token, light or dark
                        theme, and how you left views (panels open, sort order, roll mode, reminders you closed). They stay on your device, apart from
                        the sign-in token, which goes only to this site. Signing out removes the token; clearing your
                        browser&apos;s site data removes the rest.
                    </p>
                    <p>No other cookies, and none from other companies.</p>
                </Section>

                <Section id="credits" title="Credits and trademarks">
                    <p>
                        MythKeeper is an independent tool, not made by, endorsed by or connected with any game publisher.
                        Dungeons &amp; Dragons and D&amp;D Beyond are trademarks of Wizards of the Coast; other game names
                        belong to their owners. They are named here only to say what MythKeeper works with.
                    </p>
                    <p>
                        The 5th Edition sheet is written for this site and copies no text from the System Reference Document.
                        If content under an open licence is ever added (for example the SRD under Creative Commons
                        Attribution 4.0), its attribution will be given here.
                    </p>
                    <p>
                        MythKeeper is built with open-source software, among it Spring Boot, PostgreSQL, React, Vite,
                        Tailwind CSS, Lucide icons and pdf-lib, each under its own licence.
                    </p>
                </Section>
            </article>
        </div>
    );
}
