interface InputProps
    extends React.InputHTMLAttributes<HTMLInputElement> {}


export default function Input(
    props: InputProps
) {

    return (

        <input
            {...props}
            className="
                w-full

                rounded-lg

                border

                border-zinc-300

                bg-white

                px-4
                py-3

                text-zinc-900

                placeholder:text-zinc-400

                outline-none

                transition-colors

                focus:border-indigo-500
                focus:ring-2
                focus:ring-indigo-500/20

                dark:border-zinc-700
                dark:bg-zinc-950
                dark:text-zinc-100

                dark:placeholder:text-zinc-500
            "
        />

    );

}