import {
    createContext,
    useContext,
    useEffect,
    useState
} from "react";


type Theme = "dark" | "light";


interface ThemeContextType {
    theme: Theme;
    toggleTheme: () => void;
}


const ThemeContext =
    createContext<ThemeContextType | null>(null);



function getInitialTheme(): Theme {

    const savedTheme =
        localStorage.getItem("theme");


    if (
        savedTheme === "dark" ||
        savedTheme === "light"
    ) {
        return savedTheme;
    }


    return window.matchMedia(
        "(prefers-color-scheme: dark)"
    ).matches
        ? "dark"
        : "light";
}



export function ThemeProvider({
    children
}: {
    children: React.ReactNode;
}) {


    const [theme, setTheme] =
        useState<Theme>(
            getInitialTheme
        );



    useEffect(() => {

        const root =
            document.documentElement;


        root.classList.toggle(
            "dark",
            theme === "dark"
        );


        localStorage.setItem(
            "theme",
            theme
        );


    }, [theme]);



    function toggleTheme() {

        setTheme(current =>
            current === "dark"
                ? "light"
                : "dark"
        );

    }



    return (

        <ThemeContext.Provider
            value={{
                theme,
                toggleTheme
            }}
        >

            {children}

        </ThemeContext.Provider>

    );

}



// eslint-disable-next-line react-refresh/only-export-components
export function useTheme() {

    const context =
        useContext(ThemeContext);


    if (!context) {

        throw new Error(
            "useTheme must be inside ThemeProvider"
        );

    }


    return context;

}