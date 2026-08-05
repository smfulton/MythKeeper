import { BrowserRouter, Routes, Route } from "react-router-dom";

import { AuthProvider } from "./contexts/AuthContext";

import Login from "./features/auth/pages/Login";
import Register from "./features/auth/pages/Register";
import Dashboard from "./features/users/pages/Dashboard";

import ProtectedRoute from "./components/ProtectedRoute";
import AppLayout from "./components/layout/AppLayout";
import { ThemeProvider } from "./theme/ThemeProvider";
import AuthLayout from "./components/layout/AuthLayout";
import CampaignDashboard from "./features/campaign/pages/CampaignDashboard";
import CampaignWorkspace from "./features/campaign/pages/CampaignWorkspace";

export default function App() {
    return (
        <BrowserRouter>

            <ThemeProvider> 

                <AuthProvider>

                    <Routes>

                        {/* Public */}
                        <Route element={<AuthLayout />}>
                        
                            <Route
                                path="/login"
                                element={<Login />}
                            />

                            <Route
                                path="/register"
                                element={<Register />}
                            />

                        </Route>

                        {/* Protected */}
                        <Route element={<ProtectedRoute />}>

                            <Route element={<AppLayout />}>

                                <Route
                                    path="/dashboard"
                                    element={<Dashboard />}
                                />
                                <Route
                                    path="/campaigns"
                                    element={<CampaignDashboard />}
                                />
                                <Route
                                    path="/campaigns/:id"
                                    element={<CampaignWorkspace />}
                                />

                            </Route>

                        </Route>

                    </Routes>

                </AuthProvider>

            </ThemeProvider>
            
        </BrowserRouter>
    );
}