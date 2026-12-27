# frozen_string_literal: true

require "fileutils"
require_relative "lib/play_release"

case ARGV.fetch(0)
when "validate"
  config = PlayRelease::Config.new
  title = ENV.fetch("RELEASE_PR_TITLE")
  base_sha = ENV.fetch("RELEASE_BASE_SHA")
  raise "Invalid base SHA" unless base_sha.match?(/\A[0-9a-f]{40}\z/)
  base = PlayRelease.capture("git", "show", "#{base_sha}:#{PlayRelease::BUILD_CONST}")
  tag_exists = !PlayRelease.capture("git", "tag", "--list", config.tag).strip.empty?
  tag_at_head = !PlayRelease.capture("git", "tag", "--points-at", "HEAD", "--list", config.tag).strip.empty?
  config.validate_pr!(title: title, base_version: PlayRelease.version_from(base), allow_same_version: !tag_exists || tag_at_head)
  puts "Release #{config.tag}: version and #{config.notes.keys.join(', ')} notes validated"
when "validate-submission"
  submission = PlayRelease::Submission.from_env
  summary = if submission.version_code
    "Production promotion of QA versionCode #{submission.version_code}"
  else
    "Direct production submission. Internal QA skip reason: #{ENV.fetch('RELEASE_SKIP_REASON').strip}"
  end
  File.open(ENV.fetch("GITHUB_STEP_SUMMARY"), "a") { |file| file.puts(summary) } if ENV["GITHUB_STEP_SUMMARY"]
when "status"
  count = PlayRelease.sync_statuses(github: PlayRelease::GitHub.new, play: PlayRelease::Play.new)
  puts "Checked #{count} pending production release(s)"
else
  abort "Usage: ruby fastlane/release_cli.rb validate|validate-submission|status"
end
