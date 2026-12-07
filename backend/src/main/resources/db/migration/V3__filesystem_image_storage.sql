update public.projects
set cover_photo_id = null
where cover_photo_id is not null;

delete from public.project_photos;

update public.painting_schemes
set preview_storage_path = null
where preview_storage_path is not null;

alter table public.painting_schemes
  rename column preview_storage_path to preview_relative_path;

alter table public.project_photos
  rename column storage_path to relative_path;

alter table public.project_photos
  add column image_type text not null
    check (image_type in ('cover', 'reference', 'progress')),
  add column original_filename text not null
    check (length(trim(original_filename)) > 0),
  add column content_type text not null
    check (content_type in ('image/jpeg', 'image/png', 'image/webp')),
  add column file_size bigint not null
    check (file_size between 1 and 10485760),
  add constraint project_photos_image_type_step_check
    check ((image_type = 'progress') = (project_step_id is not null));
