import { useState } from "react";
import { ArrowLeft, ArrowRight, Check, Eye, EyeOff, LockKeyhole, Mail } from "lucide-react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { ErrorMessage } from "../components/Feedback";
import Logo from "../components/Logo";

export default function AuthPage({ mode = "login" }) {
  const [register, setRegister] = useState(mode === "register");
  const [showPassword, setShowPassword] = useState(false);
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [validationError, setValidationError] = useState("");
  const { user, login, register: signUp, authError, clearAuthError } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const destination = location.state?.from?.pathname ?? "/";

  if (user) return <Navigate to={user.role === "ADMIN" ? "/admin" : "/dashboard"} replace />;

  async function submit(event) {
    event.preventDefault();
    clearAuthError();
    setValidationError("");
    const normalizedEmail = email.trim();

    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail)) {
      setValidationError("Enter a valid email address.");
      return;
    }
    if (register && !/^[^@\s]+@iitu\.edu\.kz$/i.test(normalizedEmail)) {
      setValidationError("Use your university email ending in @iitu.edu.kz.");
      return;
    }
    if (register && !fullName.trim()) {
      setValidationError("Enter your name.");
      return;
    }
    if (register && password.length < 8) {
      setValidationError("Password must be at least 8 characters.");
      return;
    }
    if (!password) {
      setValidationError("Enter your password.");
      return;
    }
    if (email.length > 254 || fullName.length > 100 || password.length > 72) {
      setValidationError("One or more fields exceed the allowed length.");
      return;
    }

    setBusy(true);
    try {
      const result = register
        ? await signUp({ fullName: fullName.trim(), email: normalizedEmail, password })
        : await login({ email: normalizedEmail, password });
      navigate(result.user.role === "ADMIN" ? "/admin" : destination, { replace: true });
    } catch {
      // The auth context exposes the server's validation or sign-in error.
    } finally {
      setBusy(false);
    }
  }

  function switchMode(nextMode) {
    setRegister(nextMode);
    setValidationError("");
    clearAuthError();
  }

  return (
    <div className="auth-page">
      <header className="auth-header"><Logo /><Link to="/" className="back-link"><ArrowLeft size={16} /> Back to explore</Link></header>
      <main className="auth-grid">
        <section className="auth-story">
          <div className="story-glow" />
          <h1>CampusLoop</h1>
          <p className="story-description">A marketplace for university students.</p>
        </section>

        <section className="auth-form-side">
          <div className="auth-card">
            <h2>{register ? "Create account" : "Sign in"}</h2>
            <div className="auth-tabs" role="tablist" aria-label="Account options">
              <button type="button" role="tab" aria-selected={!register} className={!register ? "auth-tab-active" : ""} onClick={() => switchMode(false)}>Sign in</button>
              <button type="button" role="tab" aria-selected={register} className={register ? "auth-tab-active" : ""} onClick={() => switchMode(true)}>Create account</button>
            </div>
            <ErrorMessage>{validationError || authError}</ErrorMessage>
            <form className="auth-form" onSubmit={submit} noValidate>
              {register && <div className="form-field"><label htmlFor="full-name">Your name</label><div className="input-wrap"><span className="input-initial">{fullName ? fullName.charAt(0).toUpperCase() : ""}</span><input id="full-name" type="text" autoComplete="name" placeholder="How should we call you?" value={fullName} onChange={(event) => { setFullName(event.target.value); setValidationError(""); clearAuthError(); }} required maxLength={100} /></div></div>}
              <div className="form-field"><label htmlFor="email">{register ? "University email address" : "Email address"}</label><div className="input-wrap"><Mail size={17} /><input id="email" type="email" autoComplete="email" placeholder={register ? "username@iitu.edu.kz" : "you@iitu.edu.kz"} title={register ? "Use your university email ending in @iitu.edu.kz" : undefined} value={email} onChange={(event) => { setEmail(event.target.value); setValidationError(""); clearAuthError(); }} required maxLength={254} /></div>{register && <span className="field-help">Sign up with your university account (@iitu.edu.kz).</span>}</div>
              <div className="form-field"><div className="label-row"><label htmlFor="password">Password</label></div><div className="input-wrap"><LockKeyhole size={17} /><input id="password" type={showPassword ? "text" : "password"} autoComplete={register ? "new-password" : "current-password"} placeholder={register ? "At least 8 characters" : "Enter your password"} value={password} onChange={(event) => { setPassword(event.target.value); setValidationError(""); clearAuthError(); }} required minLength={register ? 8 : undefined} maxLength={72} /><button className="password-toggle" type="button" aria-label={showPassword ? "Hide password" : "Show password"} onClick={() => setShowPassword((value) => !value)}>{showPassword ? <EyeOff size={17} /> : <Eye size={17} />}</button></div></div>
              {register && <p className="password-hint"><Check size={14} /> Use at least 8 characters to keep your account safe.</p>}
              <button className="button button-primary auth-submit" type="submit" disabled={busy}>{busy ? "One moment..." : register ? "Create my account" : "Sign in"} {!busy && <ArrowRight size={17} />}</button>
            </form>
            <div className="auth-divider"><span /> <small>OR</small> <span /></div>
            <p className="auth-switch">{register ? "Already have an account?" : "New to CampusLoop?"} <button type="button" onClick={() => switchMode(!register)}>{register ? "Sign in" : "Create an account"}</button></p>
          </div>
        </section>
      </main>
    </div>
  );
}
