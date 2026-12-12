import { MetadataRoute } from "next";
import { getSiteUrl } from "@/lib/site";

export default function robots(): MetadataRoute.Robots {
    const siteUrl = getSiteUrl();
    return {
        rules: [
            {
                userAgent: "Mediapartners-Google",
                allow: "/",
            },
            {
                userAgent: "*",
                allow: "/",
                disallow: [
                    "/api/",
                    "/admin/",
                    "/dashboard/",
                    "/login",
                    "/register",
                    "/suggest/",
                    "/*/admin/",
                    "/*/dashboard/",
                    "/*/login",
                    "/*/register",
                    "/*/suggest/",
                    "/en/office/",
                    "/si/office/",
                    "/ta/office/",
                    "/en/district/",
                    "/si/district/",
                    "/ta/district/",
                    "/en/rates/",
                    "/si/rates/",
                    "/ta/rates/",
                ],
            },
        ],
        sitemap: `${siteUrl}/sitemap.xml`,
    };
}
