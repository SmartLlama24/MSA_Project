CREATE TABLE public.paint_ranges (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    brand_id uuid NOT NULL REFERENCES public.paint_brands(id),
    name text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT paint_ranges_name_not_blank CHECK (length(trim(name)) > 0),
    CONSTRAINT paint_ranges_name_trimmed CHECK (name = trim(name)),
    CONSTRAINT paint_ranges_brand_id_id_key UNIQUE (brand_id, id)
);

ALTER TABLE public.paints
    ADD COLUMN range_id uuid;

ALTER TABLE public.paints
    ADD CONSTRAINT paints_range_brand_fkey
        FOREIGN KEY (brand_id, range_id)
        REFERENCES public.paint_ranges (brand_id, id);

CREATE INDEX paint_ranges_brand_name_idx
    ON public.paint_ranges (brand_id, name);

CREATE UNIQUE INDEX paint_ranges_brand_name_lower_key
    ON public.paint_ranges (brand_id, lower(name));

CREATE INDEX paints_brand_range_name_idx
    ON public.paints (brand_id, range_id, name);
