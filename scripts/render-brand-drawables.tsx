import fs from "fs";
import path from "path";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import puppeteer from "puppeteer";
import NuwaraEliyaPostOffice from "../src/components/brand/NuwaraEliyaPostOffice";
import PillarBox from "../src/components/brand/PillarBox";
import Postmark from "../src/components/brand/Postmark";

const outDir = path.join(
    process.cwd(),
    "native-android",
    "app",
    "src",
    "main",
    "res",
    "drawable-nodpi"
);
fs.mkdirSync(outDir, { recursive: true });

const LIGHT_VARS = `
  :root {
    --background: 40 60% 96%;
    --foreground: 30 13% 9%;
    --card: 43 100% 99%;
    --primary: 358 78% 40%;
    --secondary: 45 100% 48%;
    --muted: 38 35% 91%;
    --frame: 30 13% 9%;
    --font-archivo: "Arial Narrow", "Impact", sans-serif;
    --font-plex: "Consolas", "Courier New", monospace;
  }
`;

const DARK_VARS = `
  :root {
    --background: 28 16% 7%;
    --foreground: 38 40% 93%;
    --card: 28 14% 11.5%;
    --primary: 358 78% 54%;
    --secondary: 45 96% 52%;
    --muted: 28 12% 16%;
    --frame: 33 17% 38%;
    --font-archivo: "Arial Narrow", "Impact", sans-serif;
    --font-plex: "Consolas", "Courier New", monospace;
  }
`;

function wrapHtml(markup: string, cssVars: string, width: number, height: number, extraStyle = ""): string {
    return `<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<style>
  ${cssVars}
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body {
    width: ${width}px;
    height: ${height}px;
    background: transparent;
    overflow: hidden;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  svg { width: 100%; height: 100%; display: block; }
  ${extraStyle}
</style>
</head>
<body>${markup}</body>
</html>`;
}

async function main() {
    const browser = await puppeteer.launch({
        headless: true,
        args: ["--no-sandbox", "--disable-setuid-sandbox"],
    });

    try {
        const jobs: Array<{
            file: string;
            width: number;
            height: number;
            scale: number;
            dark: boolean;
            element: React.ReactElement;
            extraStyle?: string;
        }> = [
            {
                file: "art_nuwara_eliya_light.png",
                width: 900,
                height: 150,
                scale: 2,
                dark: false,
                element: React.createElement(NuwaraEliyaPostOffice),
                extraStyle: "body > div { width: 900px; height: 150px; }",
            },
            {
                file: "art_nuwara_eliya_dark.png",
                width: 900,
                height: 150,
                scale: 2,
                dark: true,
                element: React.createElement(NuwaraEliyaPostOffice),
                extraStyle: "body > div { width: 900px; height: 150px; }",
            },
            {
                file: "art_pillar_box_light.png",
                width: 240,
                height: 330,
                scale: 2,
                dark: false,
                element: React.createElement(PillarBox),
            },
            {
                file: "art_pillar_box_dark.png",
                width: 240,
                height: 330,
                scale: 2,
                dark: true,
                element: React.createElement(PillarBox),
            },
            {
                file: "art_postmark_colombo_light.png",
                width: 150,
                height: 150,
                scale: 2,
                dark: false,
                element: React.createElement(Postmark, {
                    code: "00100",
                    size: "lg",
                    boxSize: 136,
                    tone: "ink",
                    rotate: 14,
                    label: "COLOMBO GPO",
                    bottomLabel: "ශ්‍රී ලංකා · SRI LANKA",
                    date: "17 NOV 26",
                    time: "AM 10.30",
                    bay: "A",
                    disableFilter: true,
                }),
                extraStyle: "svg { width: 136px; height: 136px; background: hsl(var(--background)); border-radius: 9999px; }",
            },
            {
                file: "art_postmark_colombo_dark.png",
                width: 150,
                height: 150,
                scale: 2,
                dark: true,
                element: React.createElement(Postmark, {
                    code: "00100",
                    size: "lg",
                    boxSize: 136,
                    tone: "ink",
                    rotate: 14,
                    label: "COLOMBO GPO",
                    bottomLabel: "ශ්‍රී ලංකා · SRI LANKA",
                    date: "17 NOV 26",
                    time: "AM 10.30",
                    bay: "A",
                    disableFilter: true,
                }),
                extraStyle: "svg { width: 136px; height: 136px; background: hsl(var(--background)); border-radius: 9999px; }",
            },
            {
                file: "art_postmark_kandy_light.png",
                width: 150,
                height: 150,
                scale: 2,
                dark: false,
                element: React.createElement(Postmark, {
                    code: "20000",
                    size: "lg",
                    boxSize: 136,
                    tone: "ink",
                    rotate: -16,
                    label: "KANDY",
                    bottomLabel: "ශ්‍රී ලංකා · SRI LANKA",
                    date: "17 NOV 26",
                    time: "PM 14.00",
                    bay: "C",
                    disableFilter: true,
                }),
                extraStyle: "svg { width: 136px; height: 136px; background: hsl(var(--background)); border-radius: 9999px; }",
            },
            {
                file: "art_postmark_kandy_dark.png",
                width: 150,
                height: 150,
                scale: 2,
                dark: true,
                element: React.createElement(Postmark, {
                    code: "20000",
                    size: "lg",
                    boxSize: 136,
                    tone: "ink",
                    rotate: -16,
                    label: "KANDY",
                    bottomLabel: "ශ්‍රී ලංකා · SRI LANKA",
                    date: "17 NOV 26",
                    time: "PM 14.00",
                    bay: "C",
                    disableFilter: true,
                }),
                extraStyle: "svg { width: 136px; height: 136px; background: hsl(var(--background)); border-radius: 9999px; }",
            },
        ];

        for (const job of jobs) {
            const page = await browser.newPage();
            await page.setViewport({
                width: job.width,
                height: job.height,
                deviceScaleFactor: job.scale,
            });
            const markup = renderToStaticMarkup(job.element);
            const html = wrapHtml(markup, job.dark ? DARK_VARS : LIGHT_VARS, job.width, job.height, job.extraStyle || "");
            await page.setContent(html, { waitUntil: "load" });
            const dest = path.join(outDir, job.file);
            await page.screenshot({ path: dest, omitBackground: true });
            await page.close();
            console.log(`Rendered ${job.file}`);
        }
    } finally {
        await browser.close();
    }
}

main().catch((err) => {
    console.error(err);
    process.exit(1);
});
