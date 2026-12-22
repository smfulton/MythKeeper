import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";

import { AuthProvider } from "./contexts/AuthContext";
import { ThemeProvider } from "./theme/ThemeProvider";

import ProtectedRoute from "./components/ProtectedRoute";
import PublicRoute from "./components/PublicRoute";
import NotFound from "./components/NotFound";
import AppLayout from "./components/layout/AppLayout";
import AuthLayout from "./components/layout/AuthLayout";

import ForgotPassword from "./features/auth/pages/ForgotPassword";
import ResetPassword from "./features/auth/pages/ResetPassword";
import Login from "./features/auth/pages/Login";
import Register from "./features/auth/pages/Register";
import Dashboard from "./features/users/pages/Dashboard";
import CampaignDashboard from "./features/campaign/pages/CampaignDashboard";
import CampaignPrintPage from "./features/campaign/backup/pages/CampaignPrintPage";
import CampaignWorkspace from "./features/campaign/pages/CampaignWorkspace";
import LiveSessionPage from "./features/campaign/live/pages/LiveSessionPage";
import TableScreenPage from "./features/campaign/screen/pages/TableScreenPage";
import JoinPage from "./features/campaign/invites/JoinPage";
import CharacterSheetPage from "./features/campaign/characters/sheet/pages/CharacterSheetPage";
import MyCharacters from "./features/characters/pages/MyCharacters";
import Settings from "./features/users/pages/Settings";
import ServerStatusPage from "./features/admin/pages/ServerStatusPage";
import LegalPage from "./features/legal/pages/LegalPage";

export default function App() {
    return (
        <BrowserRouter>
            <ThemeProvider>
                <AuthProvider>
                    <Routes>

                        {/* Public: signed-in users are redirected away */}
                        <Route element={<PublicRoute />}>
                            <Route element={<AuthLayout />}>
                                <Route path="/login" element={<Login />} />
                                <Route path="/register" element={<Register />} />
                                <Route path="/forgot-password" element={<ForgotPassword />} />
                            </Route>
                        </Route>

                        {/* Read signed in or not, also before signing up. */}
                        <Route path="/legal" element={<LegalPage />} />

                        {/* The live table on a TV, for whoever has the GM's link. */}
                        <Route path="/screen" element={<TableScreenPage />} />

                        {/* Opened from an email or an invite, signed in or not. */}
                        <Route element={<AuthLayout />}>
                            <Route path="/join" element={<JoinPage />} />
                            <Route path="/reset-password" element={<ResetPassword />} />
                        </Route>

                        {/* Protected */}
                        <Route element={<ProtectedRoute />}>
                            {/* Printed without the app around it. */}
                            <Route path="/c/:campaignId/:slug/print" element={<CampaignPrintPage />} />
                            <Route element={<AppLayout />}>
                                <Route path="/" element={<Navigate to="/dashboard" replace />} />
                                <Route path="/dashboard" element={<Dashboard />} />
                                <Route path="/campaigns" element={<CampaignDashboard />} />
                                {/* :slug is the campaign's name, for reading only: see campaignPaths */}
                                <Route path="/c/:campaignId/:slug?" element={<CampaignWorkspace />} />
                                <Route path="/c/:campaignId/:slug/:section/:itemId?" element={<CampaignWorkspace />} />
                                <Route path="/c/:campaignId/:slug/characters/:characterId/sheet" element={<CharacterSheetPage />} />
                                <Route path="/c/:campaignId/:slug/live" element={<LiveSessionPage />} />
                                <Route path="/characters" element={<MyCharacters />} />
                                <Route path="/settings" element={<Settings />} />
                                {/* Only for whoever runs the server; the API answers everyone else with 404. */}
                                <Route path="/admin" element={<ServerStatusPage />} />
                                <Route path="*" element={<NotFound />} />
                            </Route>
                        </Route>

                    </Routes>
                </AuthProvider>
            </ThemeProvider>
        </BrowserRouter>
    );
}
