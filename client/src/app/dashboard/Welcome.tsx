import { buttonVariants } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { House, Code } from "lucide-react";

import publishArticleImage from "./welcome_illustration.svg";

const Welcome = () => {
  return (
    <Card className="flex flex-row px-4 mb-4">
      <div className="flex-1">
        <h1 className="text-xl mb-2">
          Welcome to the shadcn-admin-kit e-commerce demo
        </h1>
        <div className="max-w-[40em] text-justify md:text-left">
          <p>
            This is the admin of an imaginary poster shop. Feel free to explore
            and modify the data - it&apos;s local to your computer, and will
            reset each time you reload.
          </p>
        </div>
        <div className="flex flex-col md:flex-row flex-wrap gap-2 mt-4">
          <a
            className={buttonVariants({
              variant: "outline",
            })}
            href="https://marmelab.com/shadcn-admin-kit/"
          >
            <House className="mr-2 h-4 w-4" />
            shadcn-admin-kit site
          </a>
          <a
            className={buttonVariants({
              variant: "outline",
            })}
            href="https://github.com/marmelab/shadcn-admin-kit/tree/main/src/demo"
          >
            <Code className="mr-2 h-4 w-4" />
            Source for this demo
          </a>
        </div>
      </div>
      <div
        className="hidden md:block w-64 h-36 overflow-hidden ml-auto bg-cover bg-top bg-no-repeat"
        style={{
          backgroundImage: `url(${publishArticleImage})`,
        }}
      />
    </Card>
  );
};

export default Welcome;
