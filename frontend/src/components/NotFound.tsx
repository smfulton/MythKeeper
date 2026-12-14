import { Link } from "react-router-dom";

export default function NotFound() {
    return (
        <div className="mx-auto max-w-xl p-6 text-center">
            <h1 className="text-2xl font-bold text-zinc-900 dark:text-zinc-100">
                Page not found
            </h1>
            <p className="mt-2 text-zinc-500">
                This page doesn&apos;t exist yet, or the link is wrong.
            </p>
            <Link
                to="/dashboard"
                className="mt-6 inline-block text-sm font-medium text-indigo-600 hover:text-indigo-500 dark:text-indigo-400"
            >
                Back to dashboard
            </Link>
        </div>
    );
}
