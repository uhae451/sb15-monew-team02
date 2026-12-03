import { useEffect, useId, useRef } from "react";

interface TextareaProps
  extends React.TextareaHTMLAttributes<HTMLTextAreaElement> {
  error?: string;
  label?: string;
  inputSize?: "sm" | "md";
}

const MAX_TEXTAREA_HEIGHT = 160;

export default function Textarea({
  error,
  placeholder,
  value,
  onChange,
  label,
  inputSize = "md",
  className,
  rows = 1,
  ...props
}: TextareaProps) {
  const textareaId = useId();
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = "auto";
    el.style.height = `${Math.min(el.scrollHeight, MAX_TEXTAREA_HEIGHT)}px`;
    el.style.overflowY =
      el.scrollHeight > MAX_TEXTAREA_HEIGHT ? "auto" : "hidden";
  }, [value]);

  const sizeClasses = {
    sm: "min-h-10 py-[7px] px-3",
    md: "min-h-14 py-[15px] px-5",
  };

  return (
    <div className={className}>
      {label && (
        <label htmlFor={textareaId} className="pl-1 text-16-m text-gray-600">
          {label}
        </label>
      )}

      <div
        className={`w-full border rounded-lg ${label ? "mt-1.5" : ""} ${props.disabled ? "bg-gray-50" : "bg-white"} ${sizeClasses[inputSize]} ${error ? "border-error" : "border-gray-200"} focus-within:border-cyan-500 flex items-center`}
      >
        <textarea
          ref={textareaRef}
          rows={rows}
          placeholder={placeholder}
          className={`w-full resize-none outline-none bg-transparent text-16-m block ${props.disabled ? "text-gray-400 cursor-not-allowed" : "text-gray-900"}`}
          value={value}
          onChange={onChange}
          id={textareaId}
          {...props}
        />
      </div>
      {error && <p className="mt-1.5 px-1 text-14-m text-error">{error}</p>}
    </div>
  );
}
