import { useState } from "react";

import type {
    CreateCampaignRequest
} from "../types/campaign";


interface Props {

    onCreate:
        (
            request: CreateCampaignRequest
        ) => Promise<void>;

}



export default function CampaignForm({
    onCreate
}: Props) {


    const [name, setName] =
        useState("");

    const [system, setSystem] =
        useState("");

    const [description, setDescription] =
        useState("");



    async function handleSubmit(
        event: React.FormEvent
    ) {

        event.preventDefault();


        await onCreate({

            name,
            system,
            description

        });


        setName("");
        setSystem("");
        setDescription("");

    }



    return (

        <form
            onSubmit={handleSubmit}
            className="
                rounded-xl
                border
                border-zinc-200
                bg-white
                p-6
                shadow-sm

                dark:border-zinc-800
                dark:bg-zinc-950
            "
        >

            <h2
                className="
                    mb-4
                    text-lg
                    font-semibold
                    text-zinc-900
                    dark:text-zinc-100
                "
            >
                Create Campaign
            </h2>



            <div
                className="
                    space-y-4
                "
            >

                <input
                    value={name}
                    placeholder="Campaign name"
                    onChange={
                        e => setName(e.target.value)
                    }
                    className="
                        w-full
                        rounded-lg
                        border
                        border-zinc-300
                        px-3
                        py-2

                        dark:border-zinc-700
                        dark:bg-zinc-900
                    "
                />



                <input
                    value={system}
                    placeholder="Game system"
                    onChange={
                        e => setSystem(e.target.value)
                    }
                    className="
                        w-full
                        rounded-lg
                        border
                        border-zinc-300
                        px-3
                        py-2

                        dark:border-zinc-700
                        dark:bg-zinc-900
                    "
                />



                <textarea
                    value={description}
                    placeholder="Description"
                    rows={3}
                    onChange={
                        e => setDescription(e.target.value)
                    }
                    className="
                        w-full
                        rounded-lg
                        border
                        border-zinc-300
                        px-3
                        py-2

                        dark:border-zinc-700
                        dark:bg-zinc-900
                    "
                />



                <button
                    type="submit"
                    className="
                        rounded-lg
                        bg-zinc-900
                        px-4
                        py-2
                        text-white
                        hover:bg-zinc-700

                        dark:bg-zinc-100
                        dark:text-zinc-900
                    "
                >
                    Create Campaign
                </button>


            </div>


        </form>

    );
}