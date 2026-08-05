import Card from "../../../components/ui/Card";

export default function Dashboard() {
    return (
        <div
            className="
                mx-auto
                w-full
                max-w-7xl
                space-y-6
                p-6
            "
        >

            <section>

                <h1
                    className="
                        text-3xl
                        font-bold

                        text-zinc-900
                        dark:text-zinc-100
                    "
                >
                    Welcome back
                </h1>


                <p
                    className="
                        text-zinc-600
                        dark:text-zinc-400
                    "
                >
                    Manage your campaigns and adventures.
                </p>

            </section>



            <div
                className="
                    grid
                    gap-6

                    md:grid-cols-2
                    lg:grid-cols-3
                "
            >

                <Card children="Campaigns" />

                <Card children="Characters" />

                <Card children="Sessions" />

            </div>

        </div>
    );
}
