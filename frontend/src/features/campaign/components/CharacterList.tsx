import { useEffect, useState } from "react";

import {
    getCharacters
} from "../services/campaignService";


import type {
    PlayerCharacterResponse
} from "../types/playerCharacter";



interface Props {

    campaignId: number;

}



export default function CharacterList({
    campaignId
}: Props) {


    const [characters, setCharacters] =
        useState<PlayerCharacterResponse[]>([]);



    const [loading, setLoading] =
        useState(true);



    async function loadCharacters() {

        try {

            const data =
                await getCharacters(
                    campaignId
                );


            setCharacters(data);

        }
        finally {

            setLoading(false);

        }

    }



    useEffect(() => {

        loadCharacters();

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
                Loading characters...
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
                p-5
                shadow-sm

                dark:border-zinc-800
                dark:bg-zinc-950
            "
        >

            <h2
                className="
                    text-lg
                    font-semibold
                    text-zinc-900

                    dark:text-zinc-100
                "
            >
                Characters
            </h2>



            <div
                className="
                    mt-4
                    space-y-3
                "
            >

                {
                    characters.length === 0 ? (

                        <p
                            className="
                                text-sm
                                text-zinc-500
                            "
                        >
                            No characters yet.
                        </p>

                    ) : (

                        characters.map(character => (

                            <div
                                key={character.id}
                                className="
                                    rounded-lg
                                    bg-zinc-100
                                    p-4

                                    dark:bg-zinc-900
                                "
                            >

                                <div
                                    className="
                                        flex
                                        justify-between
                                    "
                                >

                                    <h3
                                        className="
                                            font-medium
                                            text-zinc-900

                                            dark:text-zinc-100
                                        "
                                    >
                                        {character.name}
                                    </h3>


                                    <span
                                        className="
                                            text-sm
                                            text-zinc-500
                                        "
                                    >
                                        Level {character.level}
                                    </span>

                                </div>



                                <p
                                    className="
                                        mt-1
                                        text-sm
                                        text-zinc-500
                                    "
                                >
                                    {character.race}
                                    {" "}
                                    {character.className}
                                </p>



                                <p
                                    className="
                                        mt-2
                                        text-xs
                                        text-zinc-400
                                    "
                                >
                                    Owner:
                                    {" "}
                                    {character.ownerUsername}
                                </p>


                            </div>

                        ))

                    )
                }

            </div>

        </div>

    );

}