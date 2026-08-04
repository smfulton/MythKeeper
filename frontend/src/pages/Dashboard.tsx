import { useEffect, useState } from "react";
import { api } from "../api/client";

type User = {
    id: number;
    username: string;
    displayName: string;
};

export default function Dashboard() {

    const [users, setUsers] = useState<User[]>([]);

    useEffect(() => {
        api.get<User[]>("/users")
            .then(response => {
                console.log("response.data:", response.data);
                console.log("array?", Array.isArray(response.data));

                setUsers(response.data);
            })
            .catch(console.error);
    }, []);

    return (
        <div>
            <h1>Users</h1>

            <ul>
                {users.map(user => (
                    <li key={user.id}>
                        {user.displayName}
                    </li>
                ))}
            </ul>
        </div>
    );
}