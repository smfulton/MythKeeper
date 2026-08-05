import { useEffect, useState } from "react";
import { ChevronDown, ChevronRight } from "lucide-react";

import { getCampaignMembers } from "../services/campaignService";


interface CampaignMember {

    username: string;

    displayName: string;

    role: string;

    joinedAt: string;

}



interface Props {

    campaignId: number;

}



export default function CampaignMembers({
    campaignId
}: Props) {


    const [members, setMembers] =
        useState<CampaignMember[]>([]);


    const [loading, setLoading] =
        useState(true);


    const [expanded, setExpanded] =
        useState(true);



    async function loadMembers() {

        try {

            const data =
                await getCampaignMembers(
                    campaignId
                );


            setMembers(data);

        }
        finally {

            setLoading(false);

        }

    }



    useEffect(() => {

        loadMembers();

    }, [campaignId]);




    if (loading) {

        return (

            <div
                className="
                    rounded-xl
                    border
                    border-zinc-200
                    bg-white
                    p-5

                    dark:border-zinc-800
                    dark:bg-zinc-950
                "
            >
                Loading members...
            </div>

        );

    }



    return (

        <div
            className="
                rounded-xl
                border
                border-zinc-200
                bg-white
                shadow-sm

                dark:border-zinc-800
                dark:bg-zinc-950
            "
        >

            <button
                onClick={() =>
                    setExpanded(!expanded)
                }
                className="
                    flex
                    w-full
                    items-center
                    justify-between
                    px-5
                    py-4
                    text-left
                "
            >

                <div>

                    <h2
                        className="
                            text-lg
                            font-semibold
                            text-zinc-900

                            dark:text-zinc-100
                        "
                    >
                        Members
                    </h2>


                    <p
                        className="
                            text-sm
                            text-zinc-500
                        "
                    >
                        {members.length} member
                        {members.length !== 1 && "s"}
                    </p>

                </div>



                {expanded ? (

                    <ChevronDown
                        size={20}
                        className="text-zinc-500"
                    />

                ) : (

                    <ChevronRight
                        size={20}
                        className="text-zinc-500"
                    />

                )}

            </button>



            {expanded && (

                <div
                    className="
                        space-y-3
                        border-t
                        border-zinc-200
                        p-5

                        dark:border-zinc-800
                    "
                >

                    {members.length === 0 ? (

                        <p
                            className="
                                text-sm
                                text-zinc-500
                            "
                        >
                            No members yet.
                        </p>

                    ) : (

                        members.map(member => (

                            <div
                                key={member.username}
                                className="
                                    flex
                                    items-center
                                    justify-between
                                    rounded-lg
                                    bg-zinc-100
                                    px-4
                                    py-3

                                    dark:bg-zinc-900
                                "
                            >

                                <div>

                                    <p
                                        className="
                                            font-medium
                                            text-zinc-900

                                            dark:text-zinc-100
                                        "
                                    >
                                        {member.displayName}
                                    </p>


                                    <p
                                        className="
                                            text-sm
                                            text-zinc-500
                                        "
                                    >
                                        @{member.username}
                                    </p>

                                </div>



                                <span
                                    className="
                                        rounded-full
                                        bg-zinc-200
                                        px-3
                                        py-1
                                        text-xs
                                        font-medium
                                        text-zinc-700

                                        dark:bg-zinc-800
                                        dark:text-zinc-300
                                    "
                                >
                                    {member.role}
                                </span>

                            </div>

                        ))

                    )}

                </div>

            )}

        </div>

    );

}