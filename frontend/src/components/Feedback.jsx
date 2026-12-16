import { AlertCircle, CheckCircle2, LoaderCircle } from "lucide-react";

export function ErrorMessage({ children }) {
  if (!children) return null;
  return <div className="feedback feedback-error" role="alert"><AlertCircle size={17} />{children}</div>;
}

export function SuccessMessage({ children }) {
  if (!children) return null;
  return <div className="feedback feedback-success" role="status"><CheckCircle2 size={17} />{children}</div>;
}

export function Loading({ label = "Loading..." }) {
  return <div className="loading-state"><LoaderCircle className="spin" size={23} /><span>{label}</span></div>;
}
