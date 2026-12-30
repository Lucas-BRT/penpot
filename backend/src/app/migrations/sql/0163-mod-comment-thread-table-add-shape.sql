--- The layer a comment thread is attached to, where the pin is inside it (as a
--- fraction of its width and height) and its cached name. Null: no layer.
ALTER TABLE comment_thread
  ADD COLUMN shape_id uuid NULL,
  ADD COLUMN shape_offset point NULL,
  ADD COLUMN shape_name text NULL;
