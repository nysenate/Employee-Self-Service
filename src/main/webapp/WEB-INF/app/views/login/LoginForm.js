import React, { useState } from "react";
import LoginTitle from "app/views/login/LoginTitle";
import LoadingStatus from "app/components/LoadingStatus";
import {
  LOGIN_BUTTON_CLASSES,
  LOGIN_STATES,
  POST_LOGIN_PATH,
} from "app/views/login/LoginIndex";
import { useForm } from "react-hook-form";
import loginUser from "app/views/login/loginUser";

export default function LoginForm({ setState }) {
  const [isLoading, setIsLoading] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors },
    setError,
    clearErrors,
  } = useForm({ mode: "onSubmit" });

  const onSubmit = (data) => {
    setIsLoading(true);
    clearErrors();

    loginUser(data.username, data.password)
      .then((authResponse) => {
        window.location.assign(authResponse.redirectUrl || POST_LOGIN_PATH);
      })
      .catch((e) =>
        // A root error is cleared by the next submit. An error under any other name that is
        // not a registered field persists, and would block every later submit as invalid.
        setError("root.server", { type: "custom", message: e.message }),
      )
      .finally(() => setIsLoading(false));
  };

  const labelStyles = "block font-light";
  return (
    <>
      <LoginTitle>Sign in to proceed</LoginTitle>
      <form onSubmit={handleSubmit(onSubmit)}>
        <label htmlFor="username" className={labelStyles}>
          Username
        </label>
        <input
          {...register("username", { required: "Please enter your username." })}
          type="text"
          autoComplete="username"
          className={`input w-full ${errors.username ? "input--invalid" : ""}`}
          aria-invalid={errors.username ? "true" : "false"}
        />
        <label htmlFor="password" className={labelStyles + " mt-1"}>
          Password
        </label>
        <input
          {...register("password", { required: "Please enter your password." })}
          type="password"
          autoComplete="current-password"
          className={`input w-full ${errors.password ? "input--invalid" : ""}`}
          aria-invalid={errors.password ? "true" : "false"}
        />
        <div className="mt-3 flex items-center">
          <p className="w-44">
            <LoginTextLink onClick={() => setState(LOGIN_STATES.HELP)}>
              Having trouble logging in?
            </LoginTextLink>
          </p>
          {isLoading ? (
            <LoadingStatus message="Logging in…" className="text-teal-600" />
          ) : (
            <button type="submit" className={`${LOGIN_BUTTON_CLASSES} grow`}>
              Login
            </button>
          )}
        </div>
      </form>
      <div>
        <span className="absolute w-[296px] text-red-700">
          {errorMessage(errors)}
        </span>
      </div>
    </>
  );
}

function LoginTextLink({ onClick, children }) {
  return (
    <span
      onClick={onClick}
      className="text-gray-500 transition duration-300 hover:cursor-pointer hover:text-teal-600"
    >
      {children}
    </span>
  );
}

/**
 * Controls which error message is displayed, displaying only one at a time.
 */
function errorMessage(errors) {
  if (errors.username) {
    return errors.username.message;
  }
  if (errors.password) {
    return errors.password.message;
  }
  if (errors.root?.server) {
    return errors.root.server.message;
  }
  return "";
}
