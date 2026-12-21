import { Component, type ReactNode } from "react";

import { reportError } from "./errorReporting";

interface Props {
    children: ReactNode;
    /** Another page: try again. */
    resetKey?: string;
}

interface State {
    failed: boolean;
    code: string | null;
    resetKey?: string;
}

/** Instead of a blank page when something in it breaks. */
export default class ErrorBoundary extends Component<Props, State> {
    state: State = { failed: false, code: null, resetKey: this.props.resetKey };

    static getDerivedStateFromError(): Partial<State> {
        return { failed: true, code: null };
    }

    static getDerivedStateFromProps(props: Props, state: State): Partial<State> | null {
        return props.resetKey !== state.resetKey ? { failed: false, code: null, resetKey: props.resetKey } : null;
    }

    componentDidCatch(error: unknown) {
        void reportError(error).then(code => this.setState({ code }));
    }

    render() {
        if (!this.state.failed) {
            return this.props.children;
        }
        return (
            <div role="alert" className="mx-auto max-w-xl p-6 text-center">
                <h1 className="text-2xl font-bold text-zinc-900 dark:text-zinc-100">Something went wrong</h1>
                <p className="mt-2 text-zinc-600 dark:text-zinc-400">
                    This page ran into an error. What was saved before is safe.
                </p>
                {this.state.code && (
                    <p className="mt-2 text-zinc-600 dark:text-zinc-400">
                        If it keeps happening, tell whoever runs this site this error code:{" "}
                        <strong className="whitespace-nowrap font-mono text-zinc-900 dark:text-zinc-100">{this.state.code}</strong>
                    </p>
                )}
                <div className="mt-6 flex justify-center gap-3">
                    <button
                        type="button"
                        onClick={() => window.location.reload()}
                        className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-500"
                    >
                        Reload the page
                    </button>
                    {/* A full load, not a router link: the app around this may be what broke. */}
                    <a
                        href="/dashboard"
                        className="rounded-md border border-zinc-300 px-4 py-2 text-sm text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-900"
                    >
                        Go to the dashboard
                    </a>
                </div>
            </div>
        );
    }
}
