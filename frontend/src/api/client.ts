import axios from "axios";


export const api = axios.create({

    baseURL:
        "http://localhost:8080/api",

    headers: {
        "Content-Type": "application/json",
    },

});



api.interceptors.request.use(

    config => {

        const token =
            localStorage.getItem("token");

        console.log("Request:", config.url);
        console.log("Token:", token);

        if (token) {

            config.headers.Authorization =
                `Bearer ${token}`;

        }

        return config;

    },

    error => {
        return Promise.reject(error);
    }

);



api.interceptors.response.use(

    response => {

        return response;

    },


    error => {

        const status =
            error.response?.status;


        const url =
            error.config?.url;


        const isAuthRequest =
            url?.includes("/auth/login") ||
            url?.includes("/auth/register");


        if (
            status === 401 &&
            !isAuthRequest
        ) {

            localStorage.removeItem(
                "token"
            );


            window.location.href =
                "/login";

        }


        return Promise.reject(error);

    }

);